package com.elibrary.lending.domain;

/** 借阅领域规则拒绝命令的稳定原因。 */
public enum LendingFailure {
    MEMBER_SUSPENDED,
    BOOK_NOT_LENDABLE,
    ALREADY_BORROWED,
    LOAN_LIMIT_EXCEEDED,
    NO_LICENSE_AVAILABLE,
    LOAN_NOT_ACTIVE
}
