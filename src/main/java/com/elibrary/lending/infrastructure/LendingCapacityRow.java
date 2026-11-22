package com.elibrary.lending.infrastructure;

import com.elibrary.lending.domain.LendingCapacity;
import com.elibrary.lending.domain.LendingCapacityType;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

/** 数字内容授权方式、席位上限与即时占用数量的持久化视图。 */
@Getter
@Setter
@NoArgsConstructor
public class LendingCapacityRow {
    private long bookId;
    private LendingCapacityType capacityType;
    private Integer licensedSeats;
    private long activeLoans;
    private long version;
    private LocalDateTime updatedAt;

    public LendingCapacity toDomain() {
        return LendingCapacity.of(capacityType, licensedSeats);
    }
}
