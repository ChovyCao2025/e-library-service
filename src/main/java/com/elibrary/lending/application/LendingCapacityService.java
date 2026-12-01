package com.elibrary.lending.application;

import com.elibrary.lending.api.CapacityCommandFailure;
import com.elibrary.lending.api.DigitalContentType;
import com.elibrary.lending.api.LendingCapacityCommands;
import com.elibrary.lending.api.LendingCapacityCommandException;
import com.elibrary.lending.domain.CapacityRuleViolation;
import com.elibrary.lending.domain.LendingCapacityType;
import com.elibrary.shared.kernel.ClockProvider;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Objects;

/** 管理电子书有限授权与期刊无限授权。 */
@Service
@Transactional(propagation = Propagation.MANDATORY)
@RequiredArgsConstructor
public class LendingCapacityService implements LendingCapacityCommands {
    private final LendingRepository repository;
    private final LendingEventPublisher eventPublisher;
    private final ClockProvider clock;

    @Override
    public void initialize(long bookId, DigitalContentType contentType) {
        Objects.requireNonNull(contentType, "contentType");
        LendingCapacityType type = contentType == DigitalContentType.JOURNAL
                ? LendingCapacityType.UNLIMITED : LendingCapacityType.LIMITED;
        Integer licensedSeats = type == LendingCapacityType.LIMITED ? 0 : null;
        if (repository.initializeCapacity(bookId, type, licensedSeats, nowDb()) != 1) {
            throw new IllegalStateException("Unable to initialize lending capacity for book " + bookId);
        }
    }

    @Override
    public void changeLicensedSeats(long bookId, int licensedSeats) {
        var now = nowDb();
        CapacityState capacity = repository.lockCapacity(bookId);
        if (capacity == null) {
            throw new IllegalStateException("Lending capacity is missing for book " + bookId);
        }
        long activeLoans = repository.countActiveByBook(bookId, now);
        var domain = capacity.getCapacity();
        try {
            domain.changeLicensedSeats(licensedSeats, activeLoans);
        } catch (CapacityRuleViolation exception) {
            CapacityCommandFailure failure = switch (exception.getFailure()) {
                case CAPACITY_NOT_LIMITED -> CapacityCommandFailure.CAPACITY_NOT_LIMITED;
                case CAPACITY_BELOW_ACTIVE_LOANS -> CapacityCommandFailure.CAPACITY_BELOW_ACTIVE_LOANS;
            };
            throw new LendingCapacityCommandException(failure);
        }
        if (repository.updateLicensedSeats(bookId, licensedSeats, now) != 1) {
            throw new IllegalStateException("Unable to update lending capacity for book " + bookId);
        }
        eventPublisher.capacityChanged(capacity, activeLoans);
    }

    private LocalDateTime nowDb() {
        return LocalDateTime.ofInstant(clock.now(), ZoneOffset.UTC);
    }
}
