package com.elibrary.lending.domain;

import lombok.Getter;

import java.time.Duration;
import java.time.Instant;
import java.util.Objects;

/** 可配置的会员借阅上限与借期。 */
@Getter
public final class LoanPolicy {
    private final int maxActiveLoans;
    private final Duration loanPeriod;
    private final String version;

    public LoanPolicy(int maxActiveLoans, Duration loanPeriod, String version) {
        if (maxActiveLoans <= 0) {
            throw new IllegalArgumentException("max active loans must be positive");
        }
        if (loanPeriod == null || loanPeriod.isZero() || loanPeriod.isNegative()) {
            throw new IllegalArgumentException("loan period must be positive");
        }
        this.maxActiveLoans = maxActiveLoans;
        this.loanPeriod = loanPeriod;
        this.version = Objects.requireNonNull(version, "version");
    }

    public Instant dueFrom(Instant borrowedAt) {
        return borrowedAt.plus(loanPeriod);
    }
}
