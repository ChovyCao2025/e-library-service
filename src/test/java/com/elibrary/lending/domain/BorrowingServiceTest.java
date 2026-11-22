package com.elibrary.lending.domain;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** 验证借阅规则对有限授权、无限授权与会员状态的判断。 */
class BorrowingServiceTest {
    private final LoanPolicy policy = new LoanPolicy(5, Duration.ofDays(14), "test-v1");
    private final BorrowingService service = new BorrowingService(policy);
    private final Instant now = Instant.parse("2026-11-22T00:00:00Z");

    @Test
    void limitedCapacityRejectsWhenAllLicensesAreInUse() {
        assertThatThrownBy(() -> service.borrow(activeMember(), true, LendingCapacity.limited(3),
                new BorrowingFacts(1, 3, false), 1, 2, 3, now))
                .isInstanceOfSatisfying(LendingRuleViolation.class,
                        exception -> assertThat(exception.getFailure())
                                .isEqualTo(LendingFailure.NO_LICENSE_AVAILABLE));
    }

    @Test
    void unlimitedCapacityIgnoresBookLoanCount() {
        Loan loan = service.borrow(activeMember(), true, LendingCapacity.unlimited(),
                new BorrowingFacts(1, 10_000, false), 1, 2, 3, now);

        assertThat(loan.getStatus()).isEqualTo(LoanStatus.BORROWED);
        assertThat(loan.getDueAt()).isEqualTo(now.plus(Duration.ofDays(14)));
    }

    @Test
    void suspendedMemberIsRejectedBeforeCapacityRules() {
        Member suspended = new Member(10, MemberStatus.SUSPENDED);

        assertThatThrownBy(() -> service.borrow(suspended, true, LendingCapacity.limited(0),
                new BorrowingFacts(5, 0, false), 1, 2, 3, now))
                .isInstanceOfSatisfying(LendingRuleViolation.class,
                        exception -> assertThat(exception.getFailure())
                                .isEqualTo(LendingFailure.MEMBER_SUSPENDED));
    }

    private Member activeMember() {
        return new Member(10, MemberStatus.ACTIVE);
    }
}
