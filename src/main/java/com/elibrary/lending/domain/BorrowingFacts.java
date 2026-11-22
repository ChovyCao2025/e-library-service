package com.elibrary.lending.domain;

import lombok.Getter;

/** 借阅事务在取得数据库锁后读取的即时事实。 */
@Getter
public final class BorrowingFacts {
    private final long memberActiveLoans;
    private final long bookActiveLoans;
    private final boolean alreadyBorrowed;

    public BorrowingFacts(long memberActiveLoans, long bookActiveLoans, boolean alreadyBorrowed) {
        if (memberActiveLoans < 0 || bookActiveLoans < 0) {
            throw new IllegalArgumentException("active loan counts cannot be negative");
        }
        this.memberActiveLoans = memberActiveLoans;
        this.bookActiveLoans = bookActiveLoans;
        this.alreadyBorrowed = alreadyBorrowed;
    }
}
