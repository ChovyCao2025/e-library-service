package com.elibrary.lending.application;

import com.elibrary.lending.infrastructure.LoanRow;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/** 借阅事务建立或幂等重放的稳定结果。 */
@Getter
@RequiredArgsConstructor
public final class BorrowResult {
    private final LoanRow loan;
    private final boolean replay;
}
