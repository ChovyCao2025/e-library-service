package com.elibrary.lending.domain;

/** 授权容量聚合拒绝变更时使用的业务原因。 */
public enum CapacityFailure {
    CAPACITY_NOT_LIMITED,
    CAPACITY_BELOW_ACTIVE_LOANS
}
