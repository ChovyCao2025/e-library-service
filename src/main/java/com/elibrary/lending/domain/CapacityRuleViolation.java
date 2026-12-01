package com.elibrary.lending.domain;

import lombok.Getter;

/** 授权容量变更违反 Lending 业务规则。 */
@Getter
public final class CapacityRuleViolation extends RuntimeException {
    private final CapacityFailure failure;

    public CapacityRuleViolation(CapacityFailure failure) {
        super(failure.name());
        this.failure = failure;
    }
}
