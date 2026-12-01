package com.elibrary.lending.domain;

/** Lending 聚合变化对应的业务事件类型。 */
public enum LendingEventType {
    BOOK_BORROWED,
    BOOK_RETURNED,
    LOAN_EXPIRED
}
