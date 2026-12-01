package com.elibrary.catalog.application;

import com.elibrary.catalog.domain.Book;
import com.elibrary.catalog.domain.BookFormat;
import com.elibrary.catalog.domain.BookMetadata;
import com.elibrary.catalog.domain.BookStatus;
import com.elibrary.catalog.domain.CatalogEventType;
import com.elibrary.lending.api.DigitalContentType;
import com.elibrary.lending.api.LendingAvailabilityQuery;
import com.elibrary.lending.api.LendingCapacityCommands;
import com.elibrary.shared.kernel.ClockProvider;
import com.elibrary.shared.kernel.SnowflakeIdGenerator;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;

/** 书目用例服务；事务编排与领域行为、持久化实现和接口模型彼此分离。 */
@Service
@RequiredArgsConstructor
public class CatalogService {
    private final CatalogRepository repository;
    private final LendingCapacityCommands capacityCommands;
    private final CatalogEventPublisher eventPublisher;
    private final SnowflakeIdGenerator idGenerator;
    private final ClockProvider clock;
    private final ObjectProvider<BookSearchReader> searchReaderProvider;
    private final LendingAvailabilityQuery availabilityQuery;

    @Transactional(readOnly = true)
    public BookView get(long bookId, boolean includeUnpublished) {
        Book book = repository.findById(bookId);
        if (book == null || (!includeUnpublished && !book.isPubliclyVisible())) {
            throw new CatalogApplicationException(CatalogApplicationFailure.BOOK_NOT_FOUND);
        }
        return view(book);
    }

    public BookPage browse(String query, Long categoryId, String language, String format,
                           Long afterBookId, int size) {
        String normalizedQuery = query == null ? "" : query.strip();
        BookFormat normalizedFormat = BookFormat.fromNullable(format);
        long afterId = afterBookId == null ? 0L : afterBookId;

        BookSearchReader searchReader = searchReaderProvider.getIfAvailable();
        if (!normalizedQuery.isEmpty() && searchReader != null) {
            return browseSearch(searchReader, normalizedQuery, categoryId, language,
                    normalizedFormat, afterId, size);
        }

        List<Book> books = repository.browse(normalizedQuery, categoryId, language,
                normalizedFormat, BookStatus.PUBLISHED, afterId, size + 1);
        boolean hasMore = books.size() > size;
        if (hasMore) {
            books = books.subList(0, size);
        }

        var now = clock.now();
        var bookIds = books.stream().map(Book::getId).toList();
        var availabilities = availabilityQuery.findByBookIds(bookIds);
        var items = books.stream().map(book -> BookView.from(
                book, availabilities.get(book.getId()), now)).toList();
        Long nextBookId = hasMore ? books.getLast().getId() : null;
        return new BookPage(items, nextBookId, hasMore);
    }

    private BookPage browseSearch(BookSearchReader searchReader, String query,
                                  Long categoryId, String language, BookFormat format,
                                  long afterId, int size) {
        try {
            var searchQuery = new BookSearchQuery(query, categoryId, language, format, afterId);
            var matches = searchReader.search(searchQuery, size + 1);
            boolean hasMore = matches.size() > size;
            if (hasMore) {
                matches = matches.subList(0, size);
            }

            var bookIds = matches.stream().map(BookSearchView::getBookId).toList();
            var availabilities = availabilityQuery.findByBookIds(bookIds);
            var now = clock.now();
            var items = matches.stream().map(book -> BookView.from(
                    book, availabilities.get(book.getBookId()), now)).toList();
            Long nextBookId = hasMore ? matches.getLast().getBookId() : null;
            return new BookPage(items, nextBookId, hasMore);
        } catch (BookSearchUnavailableException exception) {
            throw new CatalogApplicationException(
                    CatalogApplicationFailure.SEARCH_UNAVAILABLE, null, true);
        }
    }

    @Transactional(timeout = 3)
    public BookView create(BookMetadata metadata) {
        Book book = Book.draft(idGenerator.nextId(), metadata);
        repository.insert(book, nowDb());

        capacityCommands.initialize(book.getId(),
                DigitalContentType.valueOf(metadata.getFormat().name()));
        eventPublisher.publish(CatalogEventType.BOOK_CREATED, book);
        return view(book);
    }

    @Transactional(timeout = 3)
    public BookView update(long bookId, Long expectedVersion, BookMetadata metadata) {
        if (expectedVersion == null || expectedVersion < 1) {
            throw new CatalogApplicationException(
                    CatalogApplicationFailure.VALIDATION_FAILED, "version is required");
        }

        Book book = requireBook(bookId);
        if (book.getVersion() != expectedVersion) {
            throw new CatalogApplicationException(
                    CatalogApplicationFailure.VERSION_CONFLICT, "Book version has changed");
        }
        book.updateMetadata(metadata);

        int changed = repository.updateMetadata(book, expectedVersion, nowDb());
        if (changed == 0) {
            if (repository.findById(bookId) == null) {
                throw new CatalogApplicationException(CatalogApplicationFailure.BOOK_NOT_FOUND);
            }
            throw new CatalogApplicationException(
                    CatalogApplicationFailure.VERSION_CONFLICT, "Book version has changed");
        }

        eventPublisher.publish(CatalogEventType.BOOK_UPDATED, book);
        return view(book);
    }

    @Transactional(timeout = 3)
    public BookView changeStatus(long bookId, BookStatus target) {
        CatalogEventType eventType = switch (target) {
            case PUBLISHED -> CatalogEventType.BOOK_PUBLISHED;
            case OFFLINE -> CatalogEventType.BOOK_OFFLINED;
            case DRAFT -> throw new IllegalArgumentException(
                    "DRAFT is not a supported status transition target");
        };

        Book book = requireBook(bookId);
        BookStatus previousStatus = book.getStatus();
        boolean changed = book.changeStatus(target);
        if (!changed) {
            return view(book);
        }

        if (repository.changeStatus(book, previousStatus, nowDb()) == 0) {
            Book current = repository.findById(bookId);
            if (current == null) {
                throw new CatalogApplicationException(CatalogApplicationFailure.BOOK_NOT_FOUND);
            }
            if (current.getStatus() == target) {
                return view(current);
            }
            throw new CatalogApplicationException(CatalogApplicationFailure.VERSION_CONFLICT,
                    "Book status does not allow this transition");
        }

        eventPublisher.publish(eventType, book);
        return view(book);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED, timeout = 3)
    public BookView changeLicensedSeats(long bookId, int licensedSeats) {
        Book book = requireBook(bookId);
        capacityCommands.changeLicensedSeats(bookId, licensedSeats);
        return view(book);
    }

    private Book requireBook(long bookId) {
        Book book = repository.findById(bookId);
        if (book == null) {
            throw new CatalogApplicationException(CatalogApplicationFailure.BOOK_NOT_FOUND);
        }
        return book;
    }

    private BookView view(Book book) {
        var now = clock.now();
        var availability = availabilityQuery.findByBookIds(List.of(book.getId())).get(book.getId());
        return BookView.from(book, availability, now);
    }

    private LocalDateTime nowDb() {
        return LocalDateTime.ofInstant(clock.now(), ZoneOffset.UTC);
    }
}
