package com.elibrary.catalog.application;

/** Catalog 用例无法完成时使用的稳定原因。 */
public enum CatalogApplicationFailure {
    BOOK_NOT_FOUND,
    DUPLICATE_ISBN,
    VERSION_CONFLICT,
    SEARCH_UNAVAILABLE,
    VALIDATION_FAILED
}
