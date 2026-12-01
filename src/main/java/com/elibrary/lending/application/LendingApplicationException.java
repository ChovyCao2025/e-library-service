package com.elibrary.lending.application;

import lombok.Getter;

/** Lending 应用层异常，不携带 HTTP 错误码。 */
@Getter
public final class LendingApplicationException extends RuntimeException {
    private final LendingApplicationFailure failure;
    private final Long requestId;

    public LendingApplicationException(LendingApplicationFailure failure) {
        this(failure, null, null);
    }

    public LendingApplicationException(LendingApplicationFailure failure, String detail) {
        this(failure, detail, null);
    }

    public LendingApplicationException(LendingApplicationFailure failure, String detail,
                                       Long requestId) {
        super(detail);
        this.failure = failure;
        this.requestId = requestId;
    }
}
