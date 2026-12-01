package com.elibrary.catalog.domain;

/** Catalog 聚合变化对应的业务事件类型。 */
public enum CatalogEventType {
    BOOK_CREATED,
    BOOK_UPDATED,
    BOOK_PUBLISHED,
    BOOK_OFFLINED
}
