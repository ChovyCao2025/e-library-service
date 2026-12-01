package com.elibrary.lending.api;

import java.util.List;
import java.util.Map;

/** Lending 对书目查询公开的授权可用性契约。 */
public interface LendingAvailabilityQuery {
    Map<Long, AvailabilitySnapshot> findByBookIds(List<Long> bookIds);
}
