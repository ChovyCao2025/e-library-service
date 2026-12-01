package com.elibrary.lending.application;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** 验证借阅幂等键接受范围与对应的错误码。 */
class IdempotencyKeyTest {
    @Test
    void acceptsPrintableAsciiWithoutWhitespace() {
        assertThatCode(() -> LendingService.validateIdempotencyKey("borrow-1001:A"))
                .doesNotThrowAnyException();
    }

    @Test
    void rejectsMissingWhitespaceAndOversizedKeys() {
        assertCode(null, LendingApplicationFailure.MISSING_IDEMPOTENCY_KEY);
        assertCode("has space", LendingApplicationFailure.VALIDATION_FAILED);
        assertCode("a".repeat(65), LendingApplicationFailure.VALIDATION_FAILED);
    }

    private static void assertCode(String value, LendingApplicationFailure failure) {
        assertThatThrownBy(() -> LendingService.validateIdempotencyKey(value))
                .isInstanceOfSatisfying(LendingApplicationException.class,
                        exception -> assertThat(exception.getFailure()).isEqualTo(failure));
    }
}
