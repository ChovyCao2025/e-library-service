package com.elibrary.catalog.domain;

/** Catalog 聚合拒绝命令时使用的稳定业务原因。 */
public enum CatalogFailure {
    FORMAT_CHANGE_NOT_ALLOWED,
    STATUS_TRANSITION_NOT_ALLOWED
}
