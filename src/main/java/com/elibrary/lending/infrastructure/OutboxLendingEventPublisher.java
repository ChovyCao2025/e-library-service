package com.elibrary.lending.infrastructure;

import com.elibrary.lending.application.CapacityState;
import com.elibrary.lending.application.LendingEventPublisher;
import com.elibrary.lending.domain.LendingEventType;
import com.elibrary.lending.domain.Loan;
import com.elibrary.shared.outbox.application.OutboxWriter;
import com.elibrary.shared.outbox.domain.AggregateType;
import com.elibrary.shared.outbox.domain.DomainEventType;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.LinkedHashMap;

/** 将 Lending 领域事件转换为既有 Outbox 契约。 */
@Component
@RequiredArgsConstructor
public class OutboxLendingEventPublisher implements LendingEventPublisher {
    private final OutboxWriter outbox;

    @Override
    public void publish(LendingEventType type, Loan loan) {
        var payload = new LinkedHashMap<String, Object>();
        payload.put("requestId", Long.toUnsignedString(loan.getRequestId()));
        payload.put("loanId", Long.toUnsignedString(loan.getId()));
        payload.put("userId", Long.toUnsignedString(loan.getMemberId()));
        payload.put("bookId", Long.toUnsignedString(loan.getBookId()));
        payload.put("status", loan.getStatus());
        payload.put("borrowedAt", toDb(loan.getBorrowedAt()));
        payload.put("dueAt", toDb(loan.getDueAt()));
        payload.put("closedAt", loan.getClosedAt() == null ? null : toDb(loan.getClosedAt()));
        payload.put("returnReason", loan.getReturnReason());
        outbox.append(AggregateType.LOAN, loan.getId(), toOutboxType(type),
                loan.getVersion(), payload);
    }

    @Override
    public void capacityChanged(CapacityState state, long activeLoans) {
        var capacity = state.getCapacity();
        long version = state.getVersion() + 1;
        var payload = new LinkedHashMap<String, Object>();
        payload.put("bookId", Long.toUnsignedString(state.getBookId()));
        payload.put("capacityType", capacity.getType());
        payload.put("licensedSeats", capacity.getLicensedSeats());
        payload.put("activeLoans", activeLoans);
        payload.put("capacityVersion", version);
        outbox.append(AggregateType.LENDING_CAPACITY, state.getBookId(),
                DomainEventType.CAPACITY_CHANGED, version, payload);
    }

    private static DomainEventType toOutboxType(LendingEventType type) {
        return switch (type) {
            case BOOK_BORROWED -> DomainEventType.BOOK_BORROWED;
            case BOOK_RETURNED -> DomainEventType.BOOK_RETURNED;
            case LOAN_EXPIRED -> DomainEventType.LOAN_EXPIRED;
        };
    }

    private static LocalDateTime toDb(Instant value) {
        return LocalDateTime.ofInstant(value, ZoneOffset.UTC);
    }
}
