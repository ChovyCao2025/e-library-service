package com.elibrary.lending.domain;

import lombok.Getter;

/** 不依赖 Web 或持久化框架的借阅规则错误。 */
@Getter
public final class LendingRuleViolation extends RuntimeException {
    private final LendingFailure failure;

    public LendingRuleViolation(LendingFailure failure) {
        super(failure.name());
        this.failure = failure;
    }
}
