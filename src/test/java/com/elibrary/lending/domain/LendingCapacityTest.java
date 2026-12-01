package com.elibrary.lending.domain;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** 验证授权容量调整的不变量。 */
class LendingCapacityTest {

    @Test
    void limitedCapacityCannotDropBelowActiveLoans() {
        LendingCapacity capacity = LendingCapacity.limited(5);

        assertThatThrownBy(() -> capacity.changeLicensedSeats(2, 3))
                .isInstanceOfSatisfying(CapacityRuleViolation.class,
                        exception -> assertThat(exception.getFailure())
                                .isEqualTo(CapacityFailure.CAPACITY_BELOW_ACTIVE_LOANS));
        assertThat(capacity.getLicensedSeats()).isEqualTo(5);
    }

    @Test
    void validLimitedCapacityChangeUpdatesTheAggregate() {
        LendingCapacity capacity = LendingCapacity.limited(5);

        capacity.changeLicensedSeats(3, 3);

        assertThat(capacity.getLicensedSeats()).isEqualTo(3);
    }
}
