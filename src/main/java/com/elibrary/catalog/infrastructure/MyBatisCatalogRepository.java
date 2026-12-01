package com.elibrary.catalog.infrastructure;

import com.elibrary.catalog.application.CatalogRepository;
import com.elibrary.catalog.application.CatalogApplicationException;
import com.elibrary.catalog.application.CatalogApplicationFailure;
import com.elibrary.catalog.domain.Book;
import com.elibrary.catalog.domain.BookFormat;
import com.elibrary.catalog.domain.BookMetadata;
import com.elibrary.catalog.domain.BookStatus;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Repository;
import tools.jackson.core.JacksonException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

import java.time.LocalDateTime;
import java.util.List;

/** 以 MyBatis 实现 Catalog 聚合持久化端口。 */
@Repository
@RequiredArgsConstructor
public class MyBatisCatalogRepository implements CatalogRepository {
    private final CatalogMapper mapper;
    private final ObjectMapper objectMapper;

    @Override
    public Book findById(long bookId) {
        return toDomain(mapper.findById(bookId));
    }

    @Override
    public Book lockById(long bookId) {
        return toDomain(mapper.lockSnapshot(bookId));
    }

    @Override
    public List<Book> browse(String query, Long categoryId, String language, BookFormat format,
                             BookStatus status, long afterId, int limit) {
        return mapper.browse(query, categoryId, language, format, status, afterId, limit)
                .stream().map(this::toDomain).toList();
    }

    @Override
    public void insert(Book book, LocalDateTime now) {
        try {
            mapper.insertBook(book.getId(), book.getMetadata(), book.getStatus(), now);
        } catch (DuplicateKeyException exception) {
            throw new CatalogApplicationException(CatalogApplicationFailure.DUPLICATE_ISBN);
        }
    }

    @Override
    public int updateMetadata(Book book, long expectedVersion, LocalDateTime now) {
        try {
            return mapper.updateBook(book.getId(), expectedVersion, book.getMetadata(), now);
        } catch (DuplicateKeyException exception) {
            throw new CatalogApplicationException(CatalogApplicationFailure.DUPLICATE_ISBN);
        }
    }

    @Override
    public int changeStatus(Book book, BookStatus expectedStatus, LocalDateTime now) {
        return mapper.changeStatus(book.getId(), List.of(expectedStatus), book.getStatus(),
                book.getVersion() - 1, now);
    }

    private Book toDomain(BookRow row) {
        if (row == null) {
            return null;
        }
        try {
            List<String> authors = objectMapper.readValue(row.getAuthors(), new TypeReference<>() { });
            var metadata = new BookMetadata(row.getIsbn(), row.getTitle(), row.getSubtitle(), authors,
                    row.getPublisher(), row.getCategoryId(), row.getLanguage(), row.getDescription(),
                    row.getCoverUrl(), row.getPublishedDate(), row.getFormat());
            return Book.restore(row.getBookId(), metadata, row.getStatus(), row.getVersion());
        } catch (JacksonException exception) {
            throw new IllegalStateException("Invalid authors JSON in catalog", exception);
        }
    }
}
