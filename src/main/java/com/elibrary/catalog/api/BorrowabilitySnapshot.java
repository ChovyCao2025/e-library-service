package com.elibrary.catalog.api;

/** Lending 建立借阅时需要的最小书目快照。 */
public record BorrowabilitySnapshot(long bookId, boolean borrowable, long version) {
}
