package com.elibrary.lending.application;

import com.elibrary.lending.infrastructure.LendingCapacityRow;
import com.elibrary.lending.infrastructure.LendingMapper;
import com.elibrary.shared.kernel.ClockProvider;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/** 按当前有效 Loan 批量派生数字内容的可借容量。 */
@Service
@RequiredArgsConstructor
public class LendingAvailabilityReader {
    private final LendingMapper mapper;
    private final ClockProvider clock;

    @Transactional(readOnly = true)
    public Map<Long, AvailabilitySnapshot> findByBookIds(List<Long> bookIds) {
        if (bookIds.isEmpty()) {
            return Map.of();
        }
        var now = LocalDateTime.ofInstant(clock.now(), ZoneOffset.UTC);
        return mapper.findCapacities(bookIds, now).stream()
                .map(LendingAvailabilityReader::snapshot)
                .collect(Collectors.toMap(AvailabilitySnapshot::getBookId, Function.identity()));
    }

    private static AvailabilitySnapshot snapshot(LendingCapacityRow row) {
        var capacity = row.toDomain();
        return new AvailabilitySnapshot(row.getBookId(), capacity.getType(),
                capacity.getLicensedSeats(), capacity.available(row.getActiveLoans()),
                capacity.hasRoom(row.getActiveLoans()), row.getVersion());
    }
}
