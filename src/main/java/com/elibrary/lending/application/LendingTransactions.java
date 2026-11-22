package com.elibrary.lending.application;

import com.elibrary.catalog.infrastructure.BookRow;
import com.elibrary.catalog.infrastructure.CatalogMapper;
import com.elibrary.lending.domain.BorrowingFacts;
import com.elibrary.lending.domain.BorrowingService;
import com.elibrary.lending.domain.LendingFailure;
import com.elibrary.lending.domain.LendingRuleViolation;
import com.elibrary.lending.domain.Loan;
import com.elibrary.lending.domain.LoanPolicy;
import com.elibrary.lending.domain.LoanStatus;
import com.elibrary.lending.infrastructure.LendingCapacityRow;
import com.elibrary.lending.infrastructure.LendingMapper;
import com.elibrary.lending.infrastructure.LoanRow;
import com.elibrary.lending.infrastructure.MemberRow;
import com.elibrary.shared.kernel.AppProperties;
import com.elibrary.shared.kernel.ClockProvider;
import com.elibrary.shared.kernel.SnowflakeIdGenerator;
import com.elibrary.shared.outbox.application.OutboxWriter;
import com.elibrary.shared.outbox.domain.AggregateType;
import com.elibrary.shared.outbox.domain.DomainEventType;
import com.elibrary.shared.web.api.ErrorCode;
import com.elibrary.shared.web.error.DomainException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.LinkedHashMap;

/** 数字内容借阅、归还与到期结算的权威 MySQL 事务。 */
@Service
public class LendingTransactions {
    private final LendingMapper mapper;
    private final CatalogMapper catalog;
    private final OutboxWriter outbox;
    private final SnowflakeIdGenerator idGenerator;
    private final ClockProvider clock;
    private final BorrowingService borrowingService;

    public LendingTransactions(LendingMapper mapper, CatalogMapper catalog, OutboxWriter outbox,
                               SnowflakeIdGenerator idGenerator, ClockProvider clock,
                               AppProperties appProperties) {
        this.mapper = mapper;
        this.catalog = catalog;
        this.outbox = outbox;
        this.idGenerator = idGenerator;
        this.clock = clock;
        var settings = appProperties.getLending();
        var policy = new LoanPolicy(settings.getMaxActiveLoans(),
                Duration.ofDays(settings.getLoanDays()), settings.getPolicyVersion());
        this.borrowingService = new BorrowingService(policy);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED, timeout = 3)
    public BorrowResult borrow(long userId, long bookId, String idemKey) {
        long requestId = idGenerator.nextId();
        Instant now = clock.now();
        LocalDateTime nowDb = toDb(now);

        int inserted = mapper.insertRequest(requestId, userId, idemKey, bookId, nowDb);
        if (inserted == 0) {
            LoanRow existing = mapper.findLoanByIdempotencyKey(userId, idemKey);
            if (existing == null) {
                throw new IllegalStateException("Unable to resolve duplicate borrow request");
            }
            return replay(existing, bookId);
        }

        MemberRow member = mapper.lockMember(userId);
        if (member == null) {
            throw DomainException.of(ErrorCode.MEMBER_NOT_FOUND);
        }
        BookRow book = catalog.lockSnapshot(bookId);
        if (book == null) {
            throw DomainException.of(ErrorCode.BOOK_NOT_FOUND);
        }
        LendingCapacityRow capacity = mapper.lockCapacity(bookId);
        if (capacity == null) {
            throw new IllegalStateException("Lending capacity is missing for book " + bookId);
        }

        expireOverdueLoans(userId, now);
        var facts = new BorrowingFacts(
                mapper.countActiveByMember(userId, nowDb),
                mapper.countActiveByBook(bookId, nowDb),
                mapper.existsActive(userId, bookId, nowDb));

        Loan loan = borrowingService.borrow(member.toDomain(), book.getStatus().isBorrowable(),
                capacity.toDomain(), facts, idGenerator.nextId(), requestId, bookId, now);
        LoanRow row = LoanRow.fromDomain(loan);
        try {
            mapper.insertLoan(row);
        } catch (DuplicateKeyException exception) {
            throw new LendingRuleViolation(LendingFailure.ALREADY_BORROWED);
        }
        LoanRow persisted = mapper.findLoanByIdempotencyKey(userId, idemKey);
        if (persisted == null) {
            throw new IllegalStateException("Unable to reload created loan");
        }
        writeLoanEvent(DomainEventType.BOOK_BORROWED, persisted);
        return new BorrowResult(persisted, false);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED, timeout = 3)
    public LoanRow returnLoan(long userId, long loanId) {
        LoanRow locked = mapper.lockLoan(loanId, userId);
        if (locked == null) {
            throw DomainException.of(ErrorCode.LOAN_NOT_FOUND);
        }
        if (locked.getStatus() != LoanStatus.BORROWED) {
            return locked;
        }

        Instant now = clock.now();
        Loan loan = locked.toDomain();
        if (loan.expire(now)) {
            return close(loan, DomainEventType.LOAN_EXPIRED, now);
        }
        loan.giveBack(now);
        return close(loan, DomainEventType.BOOK_RETURNED, now);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED, timeout = 3)
    public LoanRow expireLoan(long loanId) {
        LoanRow locked = mapper.lockLoanById(loanId);
        if (locked == null || locked.getStatus() != LoanStatus.BORROWED) {
            return locked;
        }
        Instant now = clock.now();
        Loan loan = locked.toDomain();
        if (!loan.expire(now)) {
            return locked;
        }
        return close(loan, DomainEventType.LOAN_EXPIRED, now);
    }

    private void expireOverdueLoans(long memberId, Instant now) {
        for (LoanRow row : mapper.findOverdueByMemberForUpdate(memberId, toDb(now))) {
            Loan loan = row.toDomain();
            if (loan.expire(now)) {
                close(loan, DomainEventType.LOAN_EXPIRED, now);
            }
        }
    }

    private LoanRow close(Loan loan, DomainEventType eventType, Instant changedAt) {
        LoanRow updated = LoanRow.fromDomain(loan);
        if (mapper.closeLoan(updated, toDb(changedAt)) != 1) {
            throw new IllegalStateException("Loan state changed while holding its database lock");
        }
        LoanRow persisted = mapper.findLoan(updated.getLoanId(), updated.getUserId());
        if (persisted == null) {
            throw new IllegalStateException("Unable to reload closed loan");
        }
        writeLoanEvent(eventType, persisted);
        return persisted;
    }

    private BorrowResult replay(LoanRow loan, long bookId) {
        if (loan.getBookId() != bookId) {
            throw DomainException.of(ErrorCode.IDEMPOTENCY_KEY_REUSED, false, loan.getRequestId());
        }
        return new BorrowResult(loan, true);
    }

    private void writeLoanEvent(DomainEventType type, LoanRow loan) {
        var payload = new LinkedHashMap<String, Object>();
        payload.put("requestId", Long.toUnsignedString(loan.getRequestId()));
        payload.put("loanId", Long.toUnsignedString(loan.getLoanId()));
        payload.put("userId", Long.toUnsignedString(loan.getUserId()));
        payload.put("bookId", Long.toUnsignedString(loan.getBookId()));
        payload.put("status", loan.getStatus());
        payload.put("borrowedAt", loan.getBorrowedAt());
        payload.put("dueAt", loan.getDueAt());
        payload.put("closedAt", loan.getClosedAt());
        payload.put("returnReason", loan.getReturnReason());
        outbox.append(AggregateType.LOAN, loan.getLoanId(), type, loan.getVersion(), payload);
    }

    private static LocalDateTime toDb(Instant value) {
        return LocalDateTime.ofInstant(value, ZoneOffset.UTC);
    }
}
