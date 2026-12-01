package com.elibrary.catalog.application;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

import java.util.List;

/** Catalog 应用层的寻址分页结果。 */
@Getter
@RequiredArgsConstructor
public final class BookPage {
    private final List<BookView> items;
    private final Long nextBookId;
    private final boolean hasMore;
}
