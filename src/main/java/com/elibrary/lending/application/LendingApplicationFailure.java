package com.elibrary.lending.application;

/** Lending 用例无法完成时使用的稳定原因。 */
public enum LendingApplicationFailure {
    BOOK_NOT_FOUND,
    MEMBER_NOT_FOUND,
    LOAN_NOT_FOUND,
    IDEMPOTENCY_KEY_REUSED,
    MISSING_IDEMPOTENCY_KEY,
    VALIDATION_FAILED
}
