package com.elibrary.lending.infrastructure;

import com.elibrary.lending.api.AvailabilitySnapshot;
import com.elibrary.lending.api.CapacityType;
import com.elibrary.lending.api.LendingAvailabilityQuery;
import com.elibrary.shared.kernel.ClockProvider;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/** 直接从 Lending 权威数据构建授权查询快照。 */
@Repository
@RequiredArgsConstructor
public class MyBatisLendingAvailabilityQuery implements LendingAvailabilityQuery {
    private final LendingMapper mapper;
    private final ClockProvider clock;

    @Override
    @Transactional(readOnly = true)
    public Map<Long, AvailabilitySnapshot> findByBookIds(List<Long> bookIds) {
        if (bookIds.isEmpty()) {
            return Map.of();
        }
        var now = LocalDateTime.ofInstant(clock.now(), ZoneOffset.UTC);
        return mapper.findCapacities(bookIds, now).stream()
                .map(MyBatisLendingAvailabilityQuery::snapshot)
                .collect(Collectors.toMap(AvailabilitySnapshot::getBookId, Function.identity()));
    }

    private static AvailabilitySnapshot snapshot(LendingCapacityRow row) {
        var capacity = row.toDomain();
        return new AvailabilitySnapshot(row.getBookId(), CapacityType.valueOf(capacity.getType().name()),
                capacity.getLicensedSeats(), capacity.available(row.getActiveLoans()),
                capacity.hasRoom(row.getActiveLoans()), row.getVersion());
    }
}
