package com.elibrary.catalog.application;

import com.elibrary.catalog.domain.Book;
import com.elibrary.catalog.domain.CatalogEventType;

/** Catalog 应用层写入领域事件所使用的输出端口。 */
public interface CatalogEventPublisher {
    void publish(CatalogEventType type, Book book);
}
