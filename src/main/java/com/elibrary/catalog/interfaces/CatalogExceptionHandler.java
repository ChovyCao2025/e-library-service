package com.elibrary.catalog.interfaces;

import com.elibrary.catalog.application.CatalogApplicationException;
import com.elibrary.catalog.domain.CatalogFailure;
import com.elibrary.catalog.domain.CatalogRuleViolation;
import com.elibrary.lending.api.LendingCapacityCommandException;
import com.elibrary.shared.web.api.ErrorCode;
import com.elibrary.shared.web.api.Resp;
import com.elibrary.shared.web.error.ErrorDetail;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/** 将 Catalog 用例与领域错误映射为 HTTP API 错误。 */
@Order(Ordered.HIGHEST_PRECEDENCE)
@RestControllerAdvice(basePackages = "com.elibrary.catalog.interfaces")
public class CatalogExceptionHandler {

    @ExceptionHandler(CatalogApplicationException.class)
    Resp<ErrorDetail> handleApplication(CatalogApplicationException exception) {
        ErrorCode code = switch (exception.getFailure()) {
            case BOOK_NOT_FOUND -> ErrorCode.BOOK_NOT_FOUND;
            case DUPLICATE_ISBN -> ErrorCode.DUPLICATE_ISBN;
            case VERSION_CONFLICT -> ErrorCode.VERSION_CONFLICT;
            case SEARCH_UNAVAILABLE -> ErrorCode.SEARCH_UNAVAILABLE;
            case VALIDATION_FAILED -> ErrorCode.VALIDATION_FAILED;
        };
        String message = exception.getMessage() == null ? code.getMsg() : exception.getMessage();
        return Resp.fail(code, message, ErrorDetail.from(exception.isRetryable(), null));
    }

    @ExceptionHandler(CatalogRuleViolation.class)
    Resp<ErrorDetail> handleRule(CatalogRuleViolation exception) {
        ErrorCode code = switch (exception.getFailure()) {
            case FORMAT_CHANGE_NOT_ALLOWED -> ErrorCode.FORMAT_CHANGE_NOT_ALLOWED;
            case STATUS_TRANSITION_NOT_ALLOWED -> ErrorCode.VERSION_CONFLICT;
        };
        String message = exception.getFailure() == CatalogFailure.STATUS_TRANSITION_NOT_ALLOWED
                ? "Book status does not allow this transition" : code.getMsg();
        return Resp.fail(code, message, ErrorDetail.from(false, null));
    }

    @ExceptionHandler(LendingCapacityCommandException.class)
    Resp<ErrorDetail> handleCapacity(LendingCapacityCommandException exception) {
        ErrorCode code = switch (exception.getFailure()) {
            case CAPACITY_NOT_LIMITED -> ErrorCode.CAPACITY_NOT_LIMITED;
            case CAPACITY_BELOW_ACTIVE_LOANS -> ErrorCode.CAPACITY_BELOW_ACTIVE_LOANS;
        };
        return Resp.fail(code, code.getMsg(), ErrorDetail.from(false, null));
    }
}
