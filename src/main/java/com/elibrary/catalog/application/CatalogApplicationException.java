package com.elibrary.catalog.application;

import lombok.Getter;

/** Catalog 应用层异常，不携带 HTTP 错误码。 */
@Getter
public final class CatalogApplicationException extends RuntimeException {
    private final CatalogApplicationFailure failure;
    private final boolean retryable;

    public CatalogApplicationException(CatalogApplicationFailure failure) {
        this(failure, null, false);
    }

    public CatalogApplicationException(CatalogApplicationFailure failure, String detail) {
        this(failure, detail, false);
    }

    public CatalogApplicationException(CatalogApplicationFailure failure, String detail,
                                       boolean retryable) {
        super(detail);
        this.failure = failure;
        this.retryable = retryable;
    }
}
