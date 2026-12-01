package com.elibrary.catalog.application;

import com.elibrary.catalog.domain.Book;
import com.elibrary.catalog.domain.BookFormat;
import com.elibrary.catalog.domain.BookStatus;

import java.time.LocalDateTime;
import java.util.List;

/** Catalog 应用层所需的持久化端口。 */
public interface CatalogRepository {
    Book findById(long bookId);

    Book lockById(long bookId);

    List<Book> browse(String query, Long categoryId, String language, BookFormat format,
                      BookStatus status, long afterId, int limit);

    void insert(Book book, LocalDateTime now);

    int updateMetadata(Book book, long expectedVersion, LocalDateTime now);

    int changeStatus(Book book, BookStatus expectedStatus, LocalDateTime now);
}
