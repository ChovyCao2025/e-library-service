package com.elibrary.lending.api;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/** 其他上下文查询 Lending 授权状态时取得的稳定快照。 */
@Getter
@RequiredArgsConstructor
public final class AvailabilitySnapshot {
    private final long bookId;
    private final CapacityType capacityType;
    private final Integer licensedSeats;
    private final Integer available;
    private final boolean hasCapacity;
    private final long version;
}
