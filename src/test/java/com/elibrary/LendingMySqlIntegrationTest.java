package com.elibrary;

import com.elibrary.lending.application.BorrowOutcome;
import com.elibrary.lending.application.LendingApplicationException;
import com.elibrary.lending.application.LendingApplicationFailure;
import com.elibrary.lending.application.LendingService;
import com.elibrary.lending.application.LoanView;
import com.elibrary.lending.domain.LendingFailure;
import com.elibrary.lending.domain.LendingRuleViolation;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.mysql.MySQLContainer;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.function.IntFunction;
import java.util.function.IntToLongFunction;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** 以真实 MySQL 验证数字授权、会员额度、到期语义与持久化幂等。 */
@Testcontainers(disabledWithoutDocker = true)
@SpringBootTest(properties = "app.role=api")
class LendingMySqlIntegrationTest {
    @Container
    static final MySQLContainer MYSQL = new MySQLContainer("mysql:8.4.7")
            .withDatabaseName("elibrary")
            .withUsername("elibrary")
            .withPassword("elibrary");

    @DynamicPropertySource
    static void database(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", MYSQL::getJdbcUrl);
        registry.add("spring.datasource.username", MYSQL::getUsername);
        registry.add("spring.datasource.password", MYSQL::getPassword);
    }

    @Autowired LendingService lending;
    @Autowired JdbcTemplate jdbc;

    @Test
    void limitedLicenseReplayAndIdempotentReturnPreserveInvariants() {
        long bookId = 2_000_001L;
        var created = lending.borrow(10_001L, bookId, "integration-001");
        var replay = lending.borrow(10_001L, bookId, "integration-001");

        assertThat(created.isReplay()).isFalse();
        assertThat(replay.isReplay()).isTrue();
        assertThat(replay.getLoan().getLoanId()).isEqualTo(created.getLoan().getLoanId());
        assertThat(activeLoansByBook(bookId)).isEqualTo(1);

        assertThatThrownBy(() -> lending.borrow(10_002L, bookId, "integration-002"))
                .isInstanceOfSatisfying(LendingRuleViolation.class,
                        exception -> assertThat(exception.getFailure())
                                .isEqualTo(LendingFailure.NO_LICENSE_AVAILABLE));
        assertThatThrownBy(() -> lending.borrow(10_001L, 1_000_001L, "integration-001"))
                .isInstanceOfSatisfying(LendingApplicationException.class,
                        exception -> assertThat(exception.getFailure())
                                .isEqualTo(LendingApplicationFailure.IDEMPOTENCY_KEY_REUSED));

        long loanId = created.getLoan().getLoanId();
        var returned = lending.returnLoan(10_001L, loanId);
        var returnedAgain = lending.returnLoan(10_001L, loanId);
        assertThat(returnedAgain.getClosedAt()).isEqualTo(returned.getClosedAt());
        assertThat(activeLoansByBook(bookId)).isZero();
        assertThat(count("SELECT COUNT(*) FROM loan WHERE user_id=10001 AND book_id=2000001"))
                .isEqualTo(1);
    }

    @Test
    void concurrentRequestsWithSameIdempotencyKeyCreateOneLoan() throws Exception {
        long userId = 11_001L;
        long bookId = 1_000_001L;
        insertActiveMembers(userId, 1);
        var ready = new CountDownLatch(2);
        var start = new CountDownLatch(1);
        try (var executor = Executors.newFixedThreadPool(2)) {
            var first = executor.submit(() -> borrowTogether(
                    userId, bookId, "integration-concurrent-001", ready, start));
            var second = executor.submit(() -> borrowTogether(
                    userId, bookId, "integration-concurrent-001", ready, start));
            assertThat(ready.await(5, TimeUnit.SECONDS)).isTrue();
            start.countDown();

            var firstResult = first.get(10, TimeUnit.SECONDS);
            var secondResult = second.get(10, TimeUnit.SECONDS);
            assertThat(firstResult.getLoan().getLoanId()).isEqualTo(secondResult.getLoan().getLoanId());
            assertThat(firstResult.isReplay()).isNotEqualTo(secondResult.isReplay());
        }

        assertThat(count("SELECT COUNT(*) FROM borrow_request WHERE user_id=11001")).isEqualTo(1);
        assertThat(count("SELECT COUNT(*) FROM loan WHERE user_id=11001 AND book_id=1000001"))
                .isEqualTo(1);
    }

    @Test
    void limitedBookNeverExceedsLicensedSeatsUnderConcurrency() throws Exception {
        long bookId = 1_000_002L;
        jdbc.update("UPDATE lending_capacity SET licensed_seats=3 WHERE book_id=?", bookId);
        insertActiveMembers(52_001L, 20);

        long succeeded = borrowConcurrently(20, index -> 52_001L + index, index -> bookId,
                index -> "limited-seat-" + index);

        assertThat(succeeded).isEqualTo(3);
        assertThat(activeLoansByBook(bookId)).isEqualTo(3);
    }

    @Test
    void journalAllowsConcurrentLoansForDifferentMembers() throws Exception {
        long journalId = 1_000_008L;
        insertActiveMembers(53_001L, 12);

        long succeeded = borrowConcurrently(12, index -> 53_001L + index, index -> journalId,
                index -> "journal-unlimited-" + index);

        assertThat(succeeded).isEqualTo(12);
        assertThat(activeLoansByBook(journalId)).isEqualTo(12);
    }

    @Test
    void memberConcurrentBorrowingStopsAtConfiguredLimit() throws Exception {
        long memberId = 54_001L;
        insertActiveMembers(memberId, 1);
        for (long bookId = 1_000_011L; bookId <= 1_000_020L; bookId++) {
            jdbc.update("UPDATE lending_capacity SET licensed_seats=100 WHERE book_id=? "
                    + "AND capacity_type='LIMITED'", bookId);
        }

        long succeeded = borrowConcurrently(10, index -> memberId,
                index -> 1_000_011L + index, index -> "member-limit-" + index);

        assertThat(succeeded).isEqualTo(5);
        assertThat(activeLoansByMember(memberId)).isEqualTo(5);
    }

    @Test
    void overdueLoanIsExpiredBeforeBorrowingSameBookAgain() {
        long memberId = 55_001L;
        long bookId = 1_000_003L;
        insertActiveMembers(memberId, 1);
        jdbc.update("INSERT INTO borrow_request(request_id,user_id,idem_key,book_id,created_at) "
                + "VALUES(?,?,?,?,UTC_TIMESTAMP(3) - INTERVAL 20 DAY)",
                9_100_001L, memberId, "old-overdue", bookId);
        jdbc.update("INSERT INTO loan(loan_id,request_id,user_id,book_id,status,borrowed_at,due_at,"
                + "policy_version,version,created_at,updated_at) "
                + "VALUES(?,?,?,?, 'BORROWED', UTC_TIMESTAMP(3) - INTERVAL 20 DAY,"
                + "UTC_TIMESTAMP(3) - INTERVAL 6 DAY, 'v1',0,"
                + "UTC_TIMESTAMP(3) - INTERVAL 20 DAY,UTC_TIMESTAMP(3) - INTERVAL 20 DAY)",
                9_200_001L, 9_100_001L, memberId, bookId);

        var created = lending.borrow(memberId, bookId, "after-expiry");

        assertThat(created.getLoan().getStatus().name()).isEqualTo("BORROWED");
        assertThat(jdbc.queryForObject("SELECT status FROM loan WHERE loan_id=9200001", String.class))
                .isEqualTo("EXPIRED");
        assertThat(activeLoansByMember(memberId)).isEqualTo(1);
        assertThat(lending.list(memberId, "EXPIRED", null, 20).getItems())
                .extracting(LoanView::getLoanId)
                .contains(9_200_001L);
        assertThat(lending.list(memberId, "ALL", null, 20).getItems()).hasSize(2);
    }

    @Test
    void suspendedMemberCannotBorrow() {
        assertThatThrownBy(() -> lending.borrow(10_003L, 1_000_004L, "suspended-member"))
                .isInstanceOfSatisfying(LendingRuleViolation.class,
                        exception -> assertThat(exception.getFailure())
                                .isEqualTo(LendingFailure.MEMBER_SUSPENDED));
    }

    private long borrowConcurrently(int requests, IntToLongFunction members,
                                    IntToLongFunction books, IntFunction<String> keys) throws Exception {
        var ready = new CountDownLatch(requests);
        var start = new CountDownLatch(1);
        List<java.util.concurrent.Future<Boolean>> futures = new ArrayList<>();
        try (var executor = Executors.newFixedThreadPool(requests)) {
            for (int index = 0; index < requests; index++) {
                final int requestIndex = index;
                futures.add(executor.submit(() -> {
                    ready.countDown();
                    assertThat(start.await(5, TimeUnit.SECONDS)).isTrue();
                    try {
                        lending.borrow(members.applyAsLong(requestIndex), books.applyAsLong(requestIndex),
                                keys.apply(requestIndex));
                        return true;
                    } catch (LendingRuleViolation exception) {
                        assertThat(exception.getFailure()).isIn(
                                LendingFailure.NO_LICENSE_AVAILABLE,
                                LendingFailure.LOAN_LIMIT_EXCEEDED);
                        return false;
                    }
                }));
            }
            assertThat(ready.await(5, TimeUnit.SECONDS)).isTrue();
            start.countDown();
            long succeeded = 0;
            for (var future : futures) {
                if (future.get(15, TimeUnit.SECONDS)) {
                    succeeded++;
                }
            }
            return succeeded;
        }
    }

    private BorrowOutcome borrowTogether(
            long userId, long bookId, String key,
            CountDownLatch ready, CountDownLatch start) throws InterruptedException {
        ready.countDown();
        assertThat(start.await(5, TimeUnit.SECONDS)).isTrue();
        return lending.borrow(userId, bookId, key);
    }

    private void insertActiveMembers(long firstId, int count) {
        for (long id = firstId; id < firstId + count; id++) {
            jdbc.update("INSERT IGNORE INTO members(member_id,name,status,created_at,updated_at) "
                    + "VALUES(?,?,'ACTIVE',UTC_TIMESTAMP(3),UTC_TIMESTAMP(3))", id, "Test Member " + id);
        }
    }

    private int activeLoansByBook(long bookId) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM loan WHERE book_id=? "
                + "AND status='BORROWED' AND due_at>UTC_TIMESTAMP(3)", Integer.class, bookId);
    }

    private int activeLoansByMember(long memberId) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM loan WHERE user_id=? "
                + "AND status='BORROWED' AND due_at>UTC_TIMESTAMP(3)", Integer.class, memberId);
    }

    private int count(String sql) {
        return jdbc.queryForObject(sql, Integer.class);
    }
}
