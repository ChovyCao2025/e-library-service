package com.elibrary.lending.application;

import com.elibrary.lending.domain.Loan;
import com.elibrary.lending.domain.LoanStatus;
import com.elibrary.lending.domain.ReturnReason;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

import java.time.Instant;

/** Lending 应用层对接口适配器提供的借阅视图。 */
@Getter
@RequiredArgsConstructor
public final class LoanView {
    private final long requestId;
    private final long loanId;
    private final long bookId;
    private final LoanStatus status;
    private final Instant borrowedAt;
    private final Instant dueAt;
    private final Instant closedAt;
    private final ReturnReason returnReason;

    public static LoanView from(Loan loan, Instant now) {
        LoanStatus effectiveStatus = loan.statusAt(now);
        Instant effectiveClosedAt = loan.getClosedAt();
        ReturnReason effectiveReason = loan.getReturnReason();
        if (effectiveStatus == LoanStatus.EXPIRED && effectiveClosedAt == null) {
            effectiveClosedAt = loan.getDueAt();
            effectiveReason = ReturnReason.EXPIRED;
        }
        return new LoanView(loan.getRequestId(), loan.getId(), loan.getBookId(), effectiveStatus,
                loan.getBorrowedAt(), loan.getDueAt(), effectiveClosedAt, effectiveReason);
    }
}
