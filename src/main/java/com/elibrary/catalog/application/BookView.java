package com.elibrary.catalog.application;

import com.elibrary.catalog.domain.Book;
import com.elibrary.catalog.domain.BookFormat;
import com.elibrary.catalog.domain.BookStatus;
import com.elibrary.lending.api.AvailabilitySnapshot;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/** Catalog 应用层对接口适配器提供的书目视图。 */
@Getter
@RequiredArgsConstructor
public final class BookView {
    private final long bookId;
    private final String isbn;
    private final String title;
    private final String subtitle;
    private final List<String> authors;
    private final String publisher;
    private final long categoryId;
    private final String language;
    private final String description;
    private final String coverUrl;
    private final LocalDate publishedDate;
    private final BookFormat format;
    private final BookStatus status;
    private final long version;
    private final AvailabilitySnapshot availability;
    private final Instant availabilityAsOf;

    public static BookView from(Book book, AvailabilitySnapshot availability, Instant asOf) {
        var metadata = book.getMetadata();
        return new BookView(book.getId(), metadata.getIsbn(), metadata.getTitle(), metadata.getSubtitle(),
                metadata.getAuthors(), metadata.getPublisher(), metadata.getCategoryId(), metadata.getLanguage(),
                metadata.getDescription(), metadata.getCoverUrl(), metadata.getPublishedDate(),
                metadata.getFormat(), book.getStatus(), book.getVersion(), availability, asOf);
    }

    public static BookView from(BookSearchView book, AvailabilitySnapshot availability, Instant asOf) {
        return new BookView(book.getBookId(), book.getIsbn(), book.getTitle(), book.getSubtitle(),
                book.getAuthors(), book.getPublisher(), book.getCategoryId(), book.getLanguage(),
                book.getDescription(), book.getCoverUrl(), book.getPublishedDate(), book.getFormat(),
                book.getStatus(), book.getVersion(), availability, asOf);
    }
}
