package com.elibrary.lending.application;

import com.elibrary.lending.domain.LendingEventType;
import com.elibrary.lending.domain.Loan;

/** Lending 应用层写入领域事件所使用的输出端口。 */
public interface LendingEventPublisher {
    void publish(LendingEventType type, Loan loan);

    void capacityChanged(CapacityState state, long activeLoans);
}
