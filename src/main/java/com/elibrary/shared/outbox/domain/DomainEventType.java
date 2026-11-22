package com.elibrary.shared.outbox.domain;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/** 对外发布的稳定领域事件名称。 */
@Getter
@RequiredArgsConstructor
public enum DomainEventType {
    BOOK_CREATED("BookCreated"),
    BOOK_UPDATED("BookUpdated"),
    BOOK_PUBLISHED("BookPublished"),
    BOOK_OFFLINED("BookOfflined"),
    BOOK_BORROWED("BookBorrowed"),
    BOOK_RETURNED("BookReturned"),
    LOAN_EXPIRED("LoanExpired"),
    CAPACITY_CHANGED("CapacityChanged");

    private final String wireValue;
}
