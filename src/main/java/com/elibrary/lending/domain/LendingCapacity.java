package com.elibrary.lending.domain;

import lombok.Getter;

import java.util.Objects;

/** 数字内容的并发授权容量；无限授权不使用席位数字。 */
@Getter
public final class LendingCapacity {
    private final LendingCapacityType type;
    private final Integer licensedSeats;

    private LendingCapacity(LendingCapacityType type, Integer licensedSeats) {
        this.type = Objects.requireNonNull(type, "type");
        this.licensedSeats = licensedSeats;
        validate();
    }

    public static LendingCapacity limited(int licensedSeats) {
        return new LendingCapacity(LendingCapacityType.LIMITED, licensedSeats);
    }

    public static LendingCapacity unlimited() {
        return new LendingCapacity(LendingCapacityType.UNLIMITED, null);
    }

    public static LendingCapacity of(LendingCapacityType type, Integer licensedSeats) {
        return new LendingCapacity(type, licensedSeats);
    }

    public boolean hasRoom(long activeLoans) {
        return type == LendingCapacityType.UNLIMITED || activeLoans < licensedSeats;
    }

    public Integer available(long activeLoans) {
        if (type == LendingCapacityType.UNLIMITED) {
            return null;
        }
        return (int) Math.max(0L, (long) licensedSeats - activeLoans);
    }

    private void validate() {
        if (type == LendingCapacityType.LIMITED && (licensedSeats == null || licensedSeats < 0)) {
            throw new IllegalArgumentException("limited capacity requires non-negative licensed seats");
        }
        if (type == LendingCapacityType.UNLIMITED && licensedSeats != null) {
            throw new IllegalArgumentException("unlimited capacity cannot define licensed seats");
        }
    }
}
