package com.elibrary.lending.application;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

import java.util.List;

/** Lending 应用层的借阅寻址分页结果。 */
@Getter
@RequiredArgsConstructor
public final class LoanPage {
    private final List<LoanView> items;
    private final Long nextLoanId;
    private final boolean hasMore;
}
