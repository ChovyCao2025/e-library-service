package com.elibrary.lending.domain;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** 验证 Loan 在归还及到期边界上的状态转换。 */
class LoanTest {
    private final Instant borrowedAt = Instant.parse("2026-11-01T00:00:00Z");
    private final LoanPolicy policy = new LoanPolicy(5, Duration.ofDays(14), "test-v1");

    @Test
    void exactDueInstantIsExpired() {
        Loan loan = Loan.start(1, 2, 3, 4, borrowedAt, policy);

        assertThat(loan.isActiveAt(loan.getDueAt())).isFalse();
        assertThat(loan.statusAt(loan.getDueAt())).isEqualTo(LoanStatus.EXPIRED);
        assertThat(loan.expire(loan.getDueAt())).isTrue();
        assertThat(loan.getClosedAt()).isEqualTo(loan.getDueAt());
        assertThat(loan.getReturnReason()).isEqualTo(ReturnReason.EXPIRED);
    }

    @Test
    void returnedLoanCannotBeReturnedAgainByDomainMethod() {
        Loan loan = Loan.start(1, 2, 3, 4, borrowedAt, policy);
        loan.giveBack(borrowedAt.plusSeconds(1));

        assertThatThrownBy(() -> loan.giveBack(borrowedAt.plusSeconds(2)))
                .isInstanceOfSatisfying(LendingRuleViolation.class,
                        exception -> assertThat(exception.getFailure())
                                .isEqualTo(LendingFailure.LOAN_NOT_ACTIVE));
    }
}
