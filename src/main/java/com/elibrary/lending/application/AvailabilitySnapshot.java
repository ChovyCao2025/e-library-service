package com.elibrary.lending.application;

import com.elibrary.lending.domain.LendingCapacityType;
import lombok.Getter;

/** Catalog 查询组装所需的即时授权容量快照。 */
@Getter
public final class AvailabilitySnapshot {
    private final long bookId;
    private final LendingCapacityType capacityType;
    private final Integer licensedSeats;
    private final Integer available;
    private final boolean hasCapacity;
    private final long version;

    public AvailabilitySnapshot(long bookId, LendingCapacityType capacityType,
                                Integer licensedSeats, Integer available,
                                boolean hasCapacity, long version) {
        this.bookId = bookId;
        this.capacityType = capacityType;
        this.licensedSeats = licensedSeats;
        this.available = available;
        this.hasCapacity = hasCapacity;
        this.version = version;
    }
}
