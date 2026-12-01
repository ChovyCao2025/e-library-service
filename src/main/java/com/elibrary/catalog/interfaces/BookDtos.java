package com.elibrary.catalog.interfaces;

import com.elibrary.catalog.application.BookView;
import com.elibrary.catalog.domain.BookFormat;
import com.elibrary.catalog.domain.BookStatus;
import com.elibrary.lending.api.CapacityType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.RequiredArgsConstructor;
import lombok.Setter;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/** 书目 API 的请求与回应模型。 */
@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class BookDtos {
    /** 借阅容量快照的权威来源。 */
    public enum AvailabilitySource {
        DATABASE
    }

    /** 书籍目前的可借数量快照。 */
    @Getter
    @RequiredArgsConstructor
    public static final class Availability {
        /** 授权方式：电子书为 LIMITED，期刊为 UNLIMITED。 */
        private final CapacityType capacityType;

        /** 有限授权购买的总席位；无限授权时为 {@code null}。 */
        private final Integer licensedSeats;

        /** 查询当下仍可建立借阅的席位数量。 */
        private final Integer available;

        /** 查询当下是否仍有授权容量。 */
        private final boolean hasCapacity;

        /** 应用程式组装此授权快照的 UTC 时间。 */
        private final Instant asOf;

        /** 授权快照来源；目前 MySQL 权威查询固定回传 {@code DATABASE}。 */
        private final AvailabilitySource source;
    }

    /** 书目明细与借阅供应状态。 */
    @Getter
    @RequiredArgsConstructor
    public static final class BookResponse {
        /** 书籍雪花识别码的十进位字串，避免 JavaScript 整数精度遗失。 */
        private final String bookId;

        /** ISBN；书目未提供时为 {@code null}。 */
        private final String isbn;

        /** 对外显示的书名。 */
        private final String title;

        /** 副标题；未提供时为 {@code null}。 */
        private final String subtitle;

        /** 依输入顺序保存的作者名称清单。 */
        private final List<String> authors;

        /** 出版者名称；未提供时为 {@code null}。 */
        private final String publisher;

        /** 书目分类识别码的十进位字串。 */
        private final String categoryId;

        /** 书目使用的语言代码或语言标记，例如 {@code en}、{@code zh-TW}。 */
        private final String language;

        /** 书目内容简介；未提供时为 {@code null}。 */
        private final String description;

        /** 封面资源位置；未提供时为 {@code null}。 */
        private final String coverUrl;

        /** 出版日期，不包含时间与时区；未提供时为 {@code null}。 */
        private final LocalDate publishedDate;

        /** 数位内容格式，目前为 {@code EBOOK} 或 {@code JOURNAL}。 */
        private final BookFormat format;

        /** 书目生命周期状态：{@code DRAFT}、{@code PUBLISHED} 或 {@code OFFLINE}。 */
        private final BookStatus status;

        /** 书目乐观锁版本；书目中继资料或状态改变时递增。 */
        private final long version;

        /** 动态授权容量快照；书目尚未建立授权资料时为 {@code null}。 */
        private final Availability availability;

        /** 将应用层书目视图转换为 HTTP 回应。 */
        public static BookResponse from(BookView view) {
            var snapshot = view.getAvailability();
            Availability availability = snapshot == null ? null
                    : new Availability(snapshot.getCapacityType(), snapshot.getLicensedSeats(),
                    snapshot.getAvailable(), snapshot.isHasCapacity(), view.getAvailabilityAsOf(),
                    AvailabilitySource.DATABASE);

            return new BookResponse(Long.toUnsignedString(view.getBookId()), view.getIsbn(), view.getTitle(),
                    view.getSubtitle(), view.getAuthors(), view.getPublisher(),
                    Long.toUnsignedString(view.getCategoryId()), view.getLanguage(), view.getDescription(),
                    view.getCoverUrl(), view.getPublishedDate(), view.getFormat(), view.getStatus(),
                    view.getVersion(), availability);
        }
    }

    /** 依书籍识别码寻址的分页查询结果。 */
    @Getter
    @RequiredArgsConstructor
    public static final class BookPage {
        /** 本页依书籍识别码升幂排列的书目资料。 */
        private final List<BookResponse> items;

        /** 下一页应传入的 afterBookId；已到最后一页时为 {@code null}。 */
        private final String nextBookId;

        /** 是否仍有下一页资料。 */
        private final boolean hasMore;

        public static BookPage from(com.elibrary.catalog.application.BookPage page) {
            return new BookPage(page.getItems().stream().map(BookResponse::from).toList(),
                    page.getNextBookId() == null ? null
                            : Long.toUnsignedString(page.getNextBookId()),
                    page.isHasMore());
        }
    }

    /** 创建与更新书目共用的元数据输入。 */
    @Getter
    @Setter
    @NoArgsConstructor
    public abstract static class BookMetadataRequest {
        /** 可选 ISBN，最多 20 字元；非空值在资料库中必须唯一。 */
        @Size(max = 20)
        private String isbn;

        /** 必填书名，最多 200 字元。 */
        @NotBlank
        @Size(max = 200)
        private String title;

        /** 可选副标题，最多 200 字元。 */
        @Size(max = 200)
        private String subtitle;

        /** 至少一位作者；每个名称必须非空且最多 100 字元。 */
        @NotEmpty
        private List<@NotBlank @Size(max = 100) String> authors;

        /** 可选出版者名称，最多 100 字元。 */
        @Size(max = 100)
        private String publisher;

        /** 必填分类识别码，由 JSON 数值或十进位字串转换为正整数。 */
        @NotNull
        @Positive
        private Long categoryId;

        /** 必填语言代码或语言标记，最多 10 字元。 */
        @NotBlank
        @Size(max = 10)
        private String language;

        /** 可选书目简介，最多 10,000 字元。 */
        @Size(max = 10000)
        private String description;

        /** 可选封面资源位置，最多 500 字元。 */
        @Size(max = 500)
        private String coverUrl;

        /** 可选出版日期，JSON 格式为 {@code yyyy-MM-dd}。 */
        private LocalDate publishedDate;

        /** 必填内容格式，不区分大小写接受 {@code EBOOK} 或 {@code JOURNAL}。 */
        @NotBlank
        private String format;
    }

    /** 创建书目的输入数据；新书由后端初始化版本。 */
    @NoArgsConstructor
    public static final class BookCreateRequest extends BookMetadataRequest {
    }

    /** 更新书目的输入数据；version 为页面读取到的当前书目版本。 */
    @Getter
    @Setter
    @NoArgsConstructor
    public static final class BookUpdateRequest extends BookMetadataRequest {
        /** 页面读取到的书目版本，用于防止旧表单覆盖其他管理员已经提交的数据。 */
        @NotNull
        @Positive
        private Long version;
    }

}
