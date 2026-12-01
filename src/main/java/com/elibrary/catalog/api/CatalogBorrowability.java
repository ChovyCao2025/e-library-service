package com.elibrary.catalog.api;

import java.util.Optional;

/** Catalog 对借阅上下文公开的同步查询契约。 */
public interface CatalogBorrowability {
    Optional<BorrowabilitySnapshot> lockForBorrowing(long bookId);
}
