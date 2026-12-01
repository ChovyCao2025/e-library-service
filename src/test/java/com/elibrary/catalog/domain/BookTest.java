package com.elibrary.catalog.domain;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** 验证 Book 聚合的元数据与生命周期规则。 */
class BookTest {

    @Test
    void validStatusChangesAdvanceVersionAndDuplicateCommandIsIdempotent() {
        Book book = Book.draft(1L, metadata(BookFormat.EBOOK));

        assertThat(book.changeStatus(BookStatus.PUBLISHED)).isTrue();
        assertThat(book.getVersion()).isEqualTo(2L);
        assertThat(book.changeStatus(BookStatus.PUBLISHED)).isFalse();
        assertThat(book.getVersion()).isEqualTo(2L);
    }

    @Test
    void metadataUpdateCannotChangeFormat() {
        Book book = Book.draft(1L, metadata(BookFormat.EBOOK));

        assertThatThrownBy(() -> book.updateMetadata(metadata(BookFormat.JOURNAL)))
                .isInstanceOfSatisfying(CatalogRuleViolation.class,
                        exception -> assertThat(exception.getFailure())
                                .isEqualTo(CatalogFailure.FORMAT_CHANGE_NOT_ALLOWED));
    }

    private static BookMetadata metadata(BookFormat format) {
        return new BookMetadata("9780000000000", "Domain-Driven Design", null,
                List.of("Author"), "Publisher", 1L, "en",
                null, null, null, format);
    }
}
