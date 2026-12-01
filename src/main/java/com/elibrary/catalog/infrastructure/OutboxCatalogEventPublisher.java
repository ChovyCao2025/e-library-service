package com.elibrary.catalog.infrastructure;

import com.elibrary.catalog.application.CatalogEventPublisher;
import com.elibrary.catalog.domain.Book;
import com.elibrary.catalog.domain.BookMetadata;
import com.elibrary.catalog.domain.CatalogEventType;
import com.elibrary.shared.outbox.application.OutboxWriter;
import com.elibrary.shared.outbox.domain.AggregateType;
import com.elibrary.shared.outbox.domain.DomainEventType;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

import java.util.LinkedHashMap;

/** 将 Catalog 领域事件转换为既有 Outbox 契约。 */
@Component
@RequiredArgsConstructor
public class OutboxCatalogEventPublisher implements CatalogEventPublisher {
    private final OutboxWriter outbox;
    private final ObjectMapper objectMapper;

    @Override
    public void publish(CatalogEventType type, Book book) {
        var metadata = book.getMetadata();
        var payload = new LinkedHashMap<String, Object>();
        payload.put("bookId", Long.toUnsignedString(book.getId()));
        payload.put("isbn", metadata.getIsbn());
        payload.put("title", metadata.getTitle());
        payload.put("subtitle", metadata.getSubtitle());
        payload.put("authors", serializeAuthors(metadata));
        payload.put("publisher", metadata.getPublisher());
        payload.put("categoryId", Long.toUnsignedString(metadata.getCategoryId()));
        payload.put("language", metadata.getLanguage());
        payload.put("description", metadata.getDescription());
        payload.put("coverUrl", metadata.getCoverUrl());
        payload.put("publishedDate", metadata.getPublishedDate());
        payload.put("format", metadata.getFormat());
        payload.put("status", book.getStatus());
        payload.put("version", book.getVersion());
        outbox.append(AggregateType.BOOK, book.getId(), toOutboxType(type), book.getVersion(), payload);
    }

    private String serializeAuthors(BookMetadata metadata) {
        try {
            return objectMapper.writeValueAsString(metadata.getAuthors());
        } catch (JacksonException exception) {
            throw new IllegalStateException("Unable to serialize catalog authors", exception);
        }
    }

    private static DomainEventType toOutboxType(CatalogEventType type) {
        return switch (type) {
            case BOOK_CREATED -> DomainEventType.BOOK_CREATED;
            case BOOK_UPDATED -> DomainEventType.BOOK_UPDATED;
            case BOOK_PUBLISHED -> DomainEventType.BOOK_PUBLISHED;
            case BOOK_OFFLINED -> DomainEventType.BOOK_OFFLINED;
        };
    }
}
