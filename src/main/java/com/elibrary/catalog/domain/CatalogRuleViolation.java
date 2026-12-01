package com.elibrary.catalog.domain;

import lombok.Getter;

/** 书目聚合检测到业务规则冲突。 */
@Getter
public final class CatalogRuleViolation extends RuntimeException {
    private final CatalogFailure failure;

    public CatalogRuleViolation(CatalogFailure failure) {
        super(failure.name());
        this.failure = failure;
    }
}
