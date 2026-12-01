package com.elibrary.lending.application;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/** 借阅用例的稳定应用结果。 */
@Getter
@RequiredArgsConstructor
public final class BorrowOutcome {
    private final LoanView loan;
    private final boolean replay;
}
