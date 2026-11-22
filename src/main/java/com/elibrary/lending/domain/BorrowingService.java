package com.elibrary.lending.domain;

import java.time.Instant;
import java.util.Objects;

/** 使用已锁定并读取的事实执行无 IO 借阅规则。 */
public final class BorrowingService {
    private final LoanPolicy policy;

    public BorrowingService(LoanPolicy policy) {
        this.policy = Objects.requireNonNull(policy, "policy");
    }

    public Loan borrow(Member member, boolean bookLendable, LendingCapacity capacity,
                       BorrowingFacts facts, long loanId, long requestId, long bookId, Instant now) {
        if (!member.isActive()) {
            throw new LendingRuleViolation(LendingFailure.MEMBER_SUSPENDED);
        }
        if (!bookLendable) {
            throw new LendingRuleViolation(LendingFailure.BOOK_NOT_LENDABLE);
        }
        if (facts.isAlreadyBorrowed()) {
            throw new LendingRuleViolation(LendingFailure.ALREADY_BORROWED);
        }
        if (facts.getMemberActiveLoans() >= policy.getMaxActiveLoans()) {
            throw new LendingRuleViolation(LendingFailure.LOAN_LIMIT_EXCEEDED);
        }
        if (!capacity.hasRoom(facts.getBookActiveLoans())) {
            throw new LendingRuleViolation(LendingFailure.NO_LICENSE_AVAILABLE);
        }
        return Loan.start(loanId, requestId, member.getId(), bookId, now, policy);
    }
}
