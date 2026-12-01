package com.elibrary.lending.application;

import com.elibrary.catalog.api.CatalogBorrowability;
import com.elibrary.lending.domain.BorrowingFacts;
import com.elibrary.lending.domain.BorrowingService;
import com.elibrary.lending.domain.LendingEventType;
import com.elibrary.lending.domain.Loan;
import com.elibrary.lending.domain.LoanPolicy;
import com.elibrary.lending.domain.LoanStatus;
import com.elibrary.shared.kernel.AppProperties;
import com.elibrary.shared.kernel.ClockProvider;
import com.elibrary.shared.kernel.SnowflakeIdGenerator;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;

/** 数字内容借阅、归还与到期结算的权威 MySQL 事务。 */
@Service
public class LendingTransactions {
    private final LendingRepository repository;
    private final CatalogBorrowability catalog;
    private final LendingEventPublisher eventPublisher;
    private final SnowflakeIdGenerator idGenerator;
    private final ClockProvider clock;
    private final BorrowingService borrowingService;

    public LendingTransactions(LendingRepository repository, CatalogBorrowability catalog,
                               LendingEventPublisher eventPublisher,
                               SnowflakeIdGenerator idGenerator, ClockProvider clock,
                               AppProperties appProperties) {
        this.repository = repository;
        this.catalog = catalog;
        this.eventPublisher = eventPublisher;
        this.idGenerator = idGenerator;
        this.clock = clock;
        // 应用配置只负责提供策略参数，具体借阅规则由无 IO 的领域服务执行。
        var settings = appProperties.getLending();
        var policy = new LoanPolicy(settings.getMaxActiveLoans(),
                Duration.ofDays(settings.getLoanDays()), settings.getPolicyVersion());
        this.borrowingService = new BorrowingService(policy);
    }

    /**
     * 在单一事务中完成借阅幂等、固定顺序加锁、领域裁决、Loan 持久化与事件记录。
     * 同一会员由会员行锁串行化，同一本书由容量行锁串行化。
     */
    @Transactional(isolation = Isolation.READ_COMMITTED, timeout = 3)
    public BorrowResult borrow(long userId, long bookId, String idemKey) {
        long requestId = idGenerator.nextId();
        Instant now = clock.now();
        LocalDateTime nowDb = toDb(now);

        // 先持久化幂等请求；唯一键冲突时读取并重放第一次请求的稳定结果。
        int inserted = repository.insertRequest(requestId, userId, idemKey, bookId, nowDb);
        if (inserted == 0) {
            Loan existing = repository.findLoanByIdempotencyKey(userId, idemKey);
            if (existing == null) {
                throw new IllegalStateException("Unable to resolve duplicate borrow request");
            }
            return replay(existing, bookId);
        }

        // 所有借阅都遵循 member -> catalog book -> capacity 的锁顺序，降低死锁风险。
        // SQL 使用 SELECT ... FOR UPDATE。同一会员并发借不同书时，只有一个事务能继续，
        // 因此后面的会员有效 Loan 计数不会被另一个借阅事务同时增加。
        var member = repository.lockMember(userId);
        if (member == null) {
            throw new LendingApplicationException(LendingApplicationFailure.MEMBER_NOT_FOUND);
        }

        // Catalog 内部使用 SELECT ... FOR SHARE。借阅事务提交前，管理员对同一 Book
        // 执行下架 UPDATE 会等待，保证本次借阅检查到的可借状态不会在事务中途改变。
        var book = catalog.lockForBorrowing(bookId)
                .orElseThrow(() -> new LendingApplicationException(
                        LendingApplicationFailure.BOOK_NOT_FOUND));

        // SQL 使用 SELECT ... FOR UPDATE。这一行是每本书的并发互斥点：不同会员同时借
        // 同一本书时会在这里排队，因此最后一个授权席位只会被一个事务使用。
        CapacityState capacity = repository.lockCapacity(bookId);
        if (capacity == null) {
            throw new IllegalStateException("Lending capacity is missing for book " + bookId);
        }

        // 先懒结算到期 Loan，再从权威 Loan 事实派生会员额度、授权占用和重复借阅状态。
        expireOverdueLoans(userId, now);

        /*
         * 下面三条是 READ_COMMITTED 下的普通一致性读，每条 SQL 可能使用不同的 Read View，
         * 并发正确性并不依赖三条查询共享同一个快照，而依赖上面已经持有的两把互斥锁：
         *
         * 1. 其他事务要为同一会员新增 Loan，必须先取得 member 锁，此时只能等待；
         * 2. 其他事务要为同一本书新增 Loan，必须先取得 capacity 锁，此时只能等待；
         * 3. 并发归还或到期只会减少有效 Loan，最多造成一次保守拒绝，不会导致超借；
         * 4. 三条查询共用 nowDb，是否到期采用同一个业务时间点。
         *
         * 因此领域服务收到 facts 后，可以基于这些事实判断会员上限、授权容量和重复借阅。
         */
        var facts = new BorrowingFacts(
                repository.countActiveByMember(userId, nowDb),
                repository.countActiveByBook(bookId, nowDb),
                repository.existsActive(userId, bookId, nowDb));

        // 应用层准备事实；领域服务统一判断会员、书目、额度、重复借阅和授权容量规则。
        Loan loan = borrowingService.borrow(member, book.borrowable(),
                capacity.getCapacity(), facts, idGenerator.nextId(), requestId, bookId, now);

        // Loan 与 Outbox 事件参加当前事务，任一步失败都会整体回滚。
        // 上述 member、book、capacity 锁会一直持有到事务提交；数据库唯一索引继续兜底
        // 同一用户重复借同一本书等遗漏或异常写入。
        repository.insertLoan(loan);
        Loan persisted = repository.findLoanByIdempotencyKey(userId, idemKey);
        if (persisted == null) {
            throw new IllegalStateException("Unable to reload created loan");
        }
        eventPublisher.publish(LendingEventType.BOOK_BORROWED, persisted);
        return new BorrowResult(persisted, false);
    }

    /** 锁定当前用户的 Loan，执行归还或到期领域行为，并持久化对应终态。 */
    @Transactional(isolation = Isolation.READ_COMMITTED, timeout = 3)
    public Loan returnLoan(long userId, long loanId) {
        Loan locked = repository.lockLoan(loanId, userId);
        if (locked == null) {
            throw new LendingApplicationException(LendingApplicationFailure.LOAN_NOT_FOUND);
        }
        if (locked.getStatus() != LoanStatus.BORROWED) {
            return locked;
        }

        Instant now = clock.now();
        // 归还发生在 dueAt 之后时，以 EXPIRED 结算，避免将已失效借阅记录为手动归还。
        if (locked.expire(now)) {
            return close(locked, LendingEventType.LOAN_EXPIRED, now);
        }
        locked.giveBack(now);
        return close(locked, LendingEventType.BOOK_RETURNED, now);
    }

    /** 供到期 Worker 调用；重复执行或尚未到期时保持幂等。 */
    @Transactional(isolation = Isolation.READ_COMMITTED, timeout = 3)
    public Loan expireLoan(long loanId) {
        Loan locked = repository.lockLoanById(loanId);
        if (locked == null || locked.getStatus() != LoanStatus.BORROWED) {
            return locked;
        }
        Instant now = clock.now();
        if (!locked.expire(now)) {
            return locked;
        }
        return close(locked, LendingEventType.LOAN_EXPIRED, now);
    }

    /** 在新借阅统计额度前，锁定并结算该会员已经到期但尚未持久化关闭的 Loan。 */
    private void expireOverdueLoans(long memberId, Instant now) {
        for (Loan loan : repository.findOverdueByMemberForUpdate(memberId, toDb(now))) {
            if (loan.expire(now)) {
                close(loan, LendingEventType.LOAN_EXPIRED, now);
            }
        }
    }

    /** 将领域对象的新终态和对应领域事件共同写入当前事务。 */
    private Loan close(Loan loan, LendingEventType eventType, Instant changedAt) {
        if (repository.closeLoan(loan, toDb(changedAt)) != 1) {
            throw new IllegalStateException("Loan state changed while holding its database lock");
        }
        Loan persisted = repository.findLoan(loan.getId(), loan.getMemberId());
        if (persisted == null) {
            throw new IllegalStateException("Unable to reload closed loan");
        }
        eventPublisher.publish(eventType, persisted);
        return persisted;
    }

    /** 校验相同幂等键仍指向原书籍，并返回第一次借阅的结果。 */
    private BorrowResult replay(Loan loan, long bookId) {
        if (loan.getBookId() != bookId) {
            throw new LendingApplicationException(
                    LendingApplicationFailure.IDEMPOTENCY_KEY_REUSED, null, loan.getRequestId());
        }
        return new BorrowResult(loan, true);
    }

    /** MySQL DATETIME 不保存时区，统一以 UTC 本地时间写入。 */
    private static LocalDateTime toDb(Instant value) {
        return LocalDateTime.ofInstant(value, ZoneOffset.UTC);
    }
}
