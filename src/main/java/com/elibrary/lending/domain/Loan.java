package com.elibrary.lending.domain;

import lombok.Getter;

import java.time.Instant;
import java.util.Objects;

/** 一次数字内容借阅及其受控生命周期。 */
@Getter
public final class Loan {
    private final long id;
    private final long requestId;
    private final long memberId;
    private final long bookId;
    private final Instant borrowedAt;
    private final Instant dueAt;
    private final String policyVersion;
    private LoanStatus status;
    private Instant closedAt;
    private ReturnReason returnReason;
    private long version;

    private Loan(long id, long requestId, long memberId, long bookId,
                 Instant borrowedAt, Instant dueAt, String policyVersion,
                 LoanStatus status, Instant closedAt, ReturnReason returnReason, long version) {
        this.id = id;
        this.requestId = requestId;
        this.memberId = memberId;
        this.bookId = bookId;
        this.borrowedAt = Objects.requireNonNull(borrowedAt, "borrowedAt");
        this.dueAt = Objects.requireNonNull(dueAt, "dueAt");
        this.policyVersion = Objects.requireNonNull(policyVersion, "policyVersion");
        this.status = Objects.requireNonNull(status, "status");
        this.closedAt = closedAt;
        this.returnReason = returnReason;
        this.version = version;
    }

    public static Loan start(long id, long requestId, long memberId, long bookId,
                             Instant now, LoanPolicy policy) {
        return new Loan(id, requestId, memberId, bookId, now, policy.dueFrom(now),
                policy.getVersion(), LoanStatus.BORROWED, null, null, 0);
    }

    public static Loan restore(long id, long requestId, long memberId, long bookId,
                               Instant borrowedAt, Instant dueAt, String policyVersion,
                               LoanStatus status, Instant closedAt, ReturnReason returnReason,
                               long version) {
        return new Loan(id, requestId, memberId, bookId, borrowedAt, dueAt, policyVersion,
                status, closedAt, returnReason, version);
    }

    public boolean isActiveAt(Instant now) {
        return status == LoanStatus.BORROWED && now.isBefore(dueAt);
    }

    public LoanStatus statusAt(Instant now) {
        return status == LoanStatus.BORROWED && !now.isBefore(dueAt)
                ? LoanStatus.EXPIRED : status;
    }

    public void giveBack(Instant now) {
        if (!isActiveAt(now)) {
            throw new LendingRuleViolation(LendingFailure.LOAN_NOT_ACTIVE);
        }
        status = LoanStatus.RETURNED;
        closedAt = now;
        returnReason = ReturnReason.MANUAL;
        version++;
    }

    public boolean expire(Instant now) {
        if (status != LoanStatus.BORROWED || now.isBefore(dueAt)) {
            return false;
        }
        status = LoanStatus.EXPIRED;
        closedAt = dueAt;
        returnReason = ReturnReason.EXPIRED;
        version++;
        return true;
    }
}
