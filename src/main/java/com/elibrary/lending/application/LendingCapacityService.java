package com.elibrary.lending.application;

import com.elibrary.catalog.domain.BookFormat;
import com.elibrary.lending.domain.LendingCapacityType;
import com.elibrary.lending.infrastructure.LendingCapacityRow;
import com.elibrary.lending.infrastructure.LendingMapper;
import com.elibrary.shared.kernel.ClockProvider;
import com.elibrary.shared.outbox.application.OutboxWriter;
import com.elibrary.shared.outbox.domain.AggregateType;
import com.elibrary.shared.outbox.domain.DomainEventType;
import com.elibrary.shared.web.api.ErrorCode;
import com.elibrary.shared.web.error.DomainException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.LinkedHashMap;

/** 管理电子书有限授权与期刊无限授权。 */
@Service
@Transactional(propagation = Propagation.MANDATORY)
@RequiredArgsConstructor
public class LendingCapacityService {
    private final LendingMapper mapper;
    private final OutboxWriter outbox;
    private final ClockProvider clock;

    public void initialize(long bookId, BookFormat format) {
        LendingCapacityType type = format == BookFormat.JOURNAL
                ? LendingCapacityType.UNLIMITED : LendingCapacityType.LIMITED;
        Integer licensedSeats = type == LendingCapacityType.LIMITED ? 0 : null;
        if (mapper.initializeCapacity(bookId, type, licensedSeats, nowDb()) != 1) {
            throw new IllegalStateException("Unable to initialize lending capacity for book " + bookId);
        }
    }

    public void changeLicensedSeats(long bookId, int licensedSeats) {
        var now = nowDb();
        LendingCapacityRow capacity = mapper.lockCapacity(bookId);
        if (capacity == null) {
            throw new IllegalStateException("Lending capacity is missing for book " + bookId);
        }
        if (capacity.getCapacityType() != LendingCapacityType.LIMITED) {
            throw DomainException.of(ErrorCode.CAPACITY_NOT_LIMITED);
        }
        long activeLoans = mapper.countActiveByBook(bookId, now);
        if (licensedSeats < activeLoans) {
            throw DomainException.of(ErrorCode.CAPACITY_BELOW_ACTIVE_LOANS);
        }
        if (mapper.updateLicensedSeats(bookId, licensedSeats, now) != 1) {
            throw new IllegalStateException("Unable to update lending capacity for book " + bookId);
        }
        LendingCapacityRow updated = mapper.findCapacity(bookId, now);
        writeCapacityChangedEvent(updated);
    }

    private void writeCapacityChangedEvent(LendingCapacityRow capacity) {
        var payload = new LinkedHashMap<String, Object>();
        payload.put("bookId", Long.toUnsignedString(capacity.getBookId()));
        payload.put("capacityType", capacity.getCapacityType());
        payload.put("licensedSeats", capacity.getLicensedSeats());
        payload.put("activeLoans", capacity.getActiveLoans());
        payload.put("capacityVersion", capacity.getVersion());
        outbox.append(AggregateType.LENDING_CAPACITY, capacity.getBookId(),
                DomainEventType.CAPACITY_CHANGED, capacity.getVersion(), payload);
    }

    private LocalDateTime nowDb() {
        return LocalDateTime.ofInstant(clock.now(), ZoneOffset.UTC);
    }
}
