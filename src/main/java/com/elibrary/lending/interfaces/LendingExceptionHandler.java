package com.elibrary.lending.interfaces;

import com.elibrary.lending.application.LendingApplicationException;
import com.elibrary.lending.api.LendingCapacityCommandException;
import com.elibrary.lending.domain.CapacityRuleViolation;
import com.elibrary.lending.domain.LendingRuleViolation;
import com.elibrary.shared.web.api.ErrorCode;
import com.elibrary.shared.web.api.Resp;
import com.elibrary.shared.web.error.ErrorDetail;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/** 将 Lending 用例与领域错误映射为 HTTP API 错误。 */
@Order(Ordered.HIGHEST_PRECEDENCE)
@RestControllerAdvice(basePackages = "com.elibrary.lending.interfaces")
public class LendingExceptionHandler {

    @ExceptionHandler(LendingApplicationException.class)
    Resp<ErrorDetail> handleApplication(LendingApplicationException exception) {
        ErrorCode code = switch (exception.getFailure()) {
            case BOOK_NOT_FOUND -> ErrorCode.BOOK_NOT_FOUND;
            case MEMBER_NOT_FOUND -> ErrorCode.MEMBER_NOT_FOUND;
            case LOAN_NOT_FOUND -> ErrorCode.LOAN_NOT_FOUND;
            case IDEMPOTENCY_KEY_REUSED -> ErrorCode.IDEMPOTENCY_KEY_REUSED;
            case MISSING_IDEMPOTENCY_KEY -> ErrorCode.MISSING_IDEMPOTENCY_KEY;
            case VALIDATION_FAILED -> ErrorCode.VALIDATION_FAILED;
        };
        String message = exception.getMessage() == null ? code.getMsg() : exception.getMessage();
        return Resp.fail(code, message, ErrorDetail.from(false, exception.getRequestId()));
    }

    @ExceptionHandler(LendingRuleViolation.class)
    Resp<ErrorDetail> handleLendingRule(LendingRuleViolation exception) {
        ErrorCode code = switch (exception.getFailure()) {
            case MEMBER_SUSPENDED -> ErrorCode.MEMBER_SUSPENDED;
            case BOOK_NOT_LENDABLE -> ErrorCode.BOOK_NOT_BORROWABLE;
            case ALREADY_BORROWED -> ErrorCode.ALREADY_BORROWED;
            case LOAN_LIMIT_EXCEEDED -> ErrorCode.LOAN_LIMIT_EXCEEDED;
            case NO_LICENSE_AVAILABLE -> ErrorCode.NO_LICENSE_AVAILABLE;
            case LOAN_NOT_ACTIVE -> ErrorCode.LOAN_NOT_ACTIVE;
        };
        return Resp.fail(code, code.getMsg(), ErrorDetail.from(false, null));
    }

    @ExceptionHandler(CapacityRuleViolation.class)
    Resp<ErrorDetail> handleCapacityRule(CapacityRuleViolation exception) {
        ErrorCode code = switch (exception.getFailure()) {
            case CAPACITY_NOT_LIMITED -> ErrorCode.CAPACITY_NOT_LIMITED;
            case CAPACITY_BELOW_ACTIVE_LOANS -> ErrorCode.CAPACITY_BELOW_ACTIVE_LOANS;
        };
        return Resp.fail(code, code.getMsg(), ErrorDetail.from(false, null));
    }

    @ExceptionHandler(LendingCapacityCommandException.class)
    Resp<ErrorDetail> handleCapacityCommand(LendingCapacityCommandException exception) {
        ErrorCode code = switch (exception.getFailure()) {
            case CAPACITY_NOT_LIMITED -> ErrorCode.CAPACITY_NOT_LIMITED;
            case CAPACITY_BELOW_ACTIVE_LOANS -> ErrorCode.CAPACITY_BELOW_ACTIVE_LOANS;
        };
        return Resp.fail(code, code.getMsg(), ErrorDetail.from(false, null));
    }
}
