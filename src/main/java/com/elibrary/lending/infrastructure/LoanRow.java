package com.elibrary.lending.infrastructure;

import com.elibrary.lending.domain.Loan;
import com.elibrary.lending.domain.LoanStatus;
import com.elibrary.lending.domain.ReturnReason;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;

/** 借阅生命周期的持久化查询模型。 */
@Getter
@Setter
@NoArgsConstructor
public class LoanRow {
    // 借阅与来源请求、使用者、书籍之间的固定关联。
    private long loanId;
    private long requestId;
    private long userId;
    private long bookId;

    // 借阅状态、有效期间及归还结果。
    private LoanStatus status;
    private Integer activeKey;
    private LocalDateTime borrowedAt;
    private LocalDateTime dueAt;
    private LocalDateTime closedAt;
    private ReturnReason returnReason;
    private String policyVersion;

    // 聚合版本与稽核时间，用于事件排序及追踪。
    private long version;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    /** 将领域 Loan 转成 MyBatis 写入与查询模型。 */
    public static LoanRow fromDomain(Loan domain) {
        LoanRow loan = new LoanRow();
        loan.setLoanId(domain.getId());
        loan.setRequestId(domain.getRequestId());
        loan.setUserId(domain.getMemberId());
        loan.setBookId(domain.getBookId());
        loan.setStatus(domain.getStatus());
        loan.setBorrowedAt(toDb(domain.getBorrowedAt()));
        loan.setDueAt(toDb(domain.getDueAt()));
        loan.setClosedAt(domain.getClosedAt() == null ? null : toDb(domain.getClosedAt()));
        loan.setReturnReason(domain.getReturnReason());
        loan.setPolicyVersion(domain.getPolicyVersion());
        loan.setVersion(domain.getVersion());
        loan.setCreatedAt(loan.getBorrowedAt());
        loan.setUpdatedAt(loan.getClosedAt() == null ? loan.getBorrowedAt() : loan.getClosedAt());
        return loan;
    }

    /** 将资料库 UTC 时间还原成不依赖持久化框架的领域 Loan。 */
    public Loan toDomain() {
        return Loan.restore(loanId, requestId, userId, bookId,
                toInstant(borrowedAt), toInstant(dueAt), policyVersion, status,
                closedAt == null ? null : toInstant(closedAt), returnReason, version);
    }

    private static LocalDateTime toDb(Instant value) {
        return LocalDateTime.ofInstant(value, ZoneOffset.UTC);
    }

    private static Instant toInstant(LocalDateTime value) {
        return value.toInstant(ZoneOffset.UTC);
    }
}
