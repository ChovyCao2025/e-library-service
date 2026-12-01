package com.elibrary.catalog.domain;

import lombok.Getter;

import java.util.Objects;

/** 书目聚合根，维护可编辑资料、生命周期状态与版本。 */
@Getter
public final class Book {
    private final long id;
    private BookMetadata metadata;
    private BookStatus status;
    private long version;

    private Book(long id, BookMetadata metadata, BookStatus status, long version) {
        if (id <= 0) {
            throw new IllegalArgumentException("book id must be positive");
        }
        if (version < 1) {
            throw new IllegalArgumentException("book version must be positive");
        }
        this.id = id;
        this.metadata = Objects.requireNonNull(metadata, "metadata");
        this.status = Objects.requireNonNull(status, "status");
        this.version = version;
    }

    public static Book draft(long id, BookMetadata metadata) {
        return new Book(id, metadata, BookStatus.DRAFT, 1);
    }

    public static Book restore(long id, BookMetadata metadata, BookStatus status, long version) {
        return new Book(id, metadata, status, version);
    }

    public void updateMetadata(BookMetadata updated) {
        Objects.requireNonNull(updated, "updated");
        if (metadata.getFormat() != updated.getFormat()) {
            throw new CatalogRuleViolation(CatalogFailure.FORMAT_CHANGE_NOT_ALLOWED);
        }
        metadata = updated;
        version++;
    }

    /** 重复迁移保持幂等；合法的新迁移会推进聚合版本。 */
    public boolean changeStatus(BookStatus target) {
        Objects.requireNonNull(target, "target");
        if (status == target) {
            return false;
        }
        if (!target.allowedSourceStatuses().contains(status)) {
            throw new CatalogRuleViolation(CatalogFailure.STATUS_TRANSITION_NOT_ALLOWED);
        }
        status = target;
        version++;
        return true;
    }

    public boolean isPubliclyVisible() {
        return status.isPubliclyVisible();
    }
}
