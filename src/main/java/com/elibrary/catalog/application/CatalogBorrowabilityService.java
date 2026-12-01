package com.elibrary.catalog.application;

import com.elibrary.catalog.api.BorrowabilitySnapshot;
import com.elibrary.catalog.api.CatalogBorrowability;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.Optional;

/** 通过 Catalog 公开契约提供事务内书目可借快照。 */
@Service
@RequiredArgsConstructor
public class CatalogBorrowabilityService implements CatalogBorrowability {
    private final CatalogRepository repository;

    @Override
    public Optional<BorrowabilitySnapshot> lockForBorrowing(long bookId) {
        var book = repository.lockById(bookId);
        return book == null
                ? Optional.empty()
                : Optional.of(new BorrowabilitySnapshot(
                book.getId(), book.getStatus().isBorrowable(), book.getVersion()));
    }
}
