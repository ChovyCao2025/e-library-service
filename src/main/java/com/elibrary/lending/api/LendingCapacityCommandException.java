package com.elibrary.lending.api;

import lombok.Getter;

/** Lending 容量命令契约向调用方公开的业务异常。 */
@Getter
public final class LendingCapacityCommandException extends RuntimeException {
    private final CapacityCommandFailure failure;

    public LendingCapacityCommandException(CapacityCommandFailure failure) {
        super(failure.name());
        this.failure = failure;
    }
}
