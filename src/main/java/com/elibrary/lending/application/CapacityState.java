package com.elibrary.lending.application;

import com.elibrary.lending.domain.LendingCapacity;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/** 应用层执行授权命令时使用的容量聚合及持久化版本。 */
@Getter
@RequiredArgsConstructor
public final class CapacityState {
    private final long bookId;
    private final LendingCapacity capacity;
    private final long version;
}
