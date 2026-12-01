package com.elibrary.lending.api;

/** 授权容量公开命令被拒绝时使用的原因。 */
public enum CapacityCommandFailure {
    CAPACITY_NOT_LIMITED,
    CAPACITY_BELOW_ACTIVE_LOANS
}
