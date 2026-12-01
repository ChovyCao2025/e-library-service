package com.elibrary.lending.application;

import com.elibrary.lending.domain.LoanStatus;
import com.elibrary.shared.kernel.ClockProvider;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.ZoneOffset;

/**
 * 借阅用例入口。写入操作交由 {@link LendingTransactions} 在单一 MySQL 交易内完成，
 * 本服务负责输入验证、应用视图转换及唯读查询。
 */
@Service
@RequiredArgsConstructor
public class LendingService {
    private final LendingTransactions transactions;
    private final LendingRepository repository;
    private final ClockProvider clock;

    /**
     * 借阅指定书籍。相同使用者、幂等键与书籍会重放既有结果；
     * 相同幂等键改用其他书籍时回传语义错误。
     */
    public BorrowOutcome borrow(long userId, long bookId, String idemKey) {
        validateIdempotencyKey(idemKey);

        var result = transactions.borrow(userId, bookId, idemKey);
        return new BorrowOutcome(
                LoanView.from(result.getLoan(), clock.now()), result.isReplay());
    }

    /** 归还指定借阅；重复归还直接回传第一次归还后的稳定结果。 */
    public LoanView returnLoan(long userId, long loanId) {
        return LoanView.from(transactions.returnLoan(userId, loanId), clock.now());
    }

    /** 由到期清理 Worker 调用；有效性判断本身不依赖本方法及时执行。 */
    public void expireLoan(long loanId) {
        transactions.expireLoan(loanId);
    }

    /** 依使用者范围查询单笔借阅，避免跨使用者存取。 */
    @Transactional(readOnly = true)
    public LoanView getLoan(long userId, long loanId) {
        var loan = repository.findLoan(loanId, userId);
        if (loan == null) {
            throw new LendingApplicationException(LendingApplicationFailure.LOAN_NOT_FOUND);
        }
        return LoanView.from(loan, clock.now());
    }

    /** 依借阅状态列出目前使用者的借阅资料，下一页从 afterLoanId 之后继续。 */
    @Transactional(readOnly = true)
    public LoanPage list(long userId, String status, Long afterLoanId, int size) {
        LoanStatus normalized;
        try {
            normalized = status != null && status.strip().equalsIgnoreCase("ALL")
                    ? null : LoanStatus.fromNullable(status);
        } catch (IllegalArgumentException exception) {
            throw new IllegalArgumentException("Invalid loan status");
        }

        // 多读取一笔判断下一页，避免额外执行 COUNT 查询。
        var now = clock.now();
        var loans = repository.listLoans(userId, normalized,
                LocalDateTime.ofInstant(now, ZoneOffset.UTC), afterLoanId, size + 1);
        boolean hasMore = loans.size() > size;
        if (hasMore) {
            loans = loans.subList(0, size);
        }

        Long nextLoanId = null;
        if (hasMore) {
            nextLoanId = loans.getLast().getId();
        }
        return new LoanPage(
                loans.stream().map(loan -> LoanView.from(loan, now)).toList(),
                nextLoanId, hasMore);
    }

    /** 验证幂等键可安全储存及比较，限制为 1 至 64 个不含空白的可列印 ASCII 字元。 */
    public static void validateIdempotencyKey(String key) {
        if (key == null || key.isEmpty()) {
            throw new LendingApplicationException(
                    LendingApplicationFailure.MISSING_IDEMPOTENCY_KEY);
        }
        if (key.length() > 64 || key.chars().anyMatch(ch -> ch < 0x21 || ch > 0x7e)) {
            throw new LendingApplicationException(LendingApplicationFailure.VALIDATION_FAILED,
                    "Idempotency-Key must be 1-64 printable ASCII characters without whitespace");
        }
    }
}
