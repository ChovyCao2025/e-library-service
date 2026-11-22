package com.elibrary.lending.infrastructure;

import com.elibrary.lending.application.LendingService;
import com.elibrary.shared.kernel.AppProperties;
import com.elibrary.shared.kernel.ClockProvider;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.time.ZoneOffset;

/**
 * 将已经按 dueAt 失效的借阅整理为 EXPIRED 持久化状态。
 * 业务有效性由查询时间判断，因此 Worker 延迟不占用授权或会员额度。
 */
@Component
@RequiredArgsConstructor
public class LoanExpiryWorker {
    private static final Logger log = LoggerFactory.getLogger(LoanExpiryWorker.class);
    private final LendingMapper mapper;
    private final LendingService lending;
    private final ClockProvider clock;
    private final AppProperties properties;

    /** 分批寻找已到期 Loan，并逐笔调用幂等的到期事务。 */
    @Scheduled(fixedDelayString = "${app.lending.expiry-interval:30s}")
    public void expireLoans() {
        if (!workerEnabled()) return;
        var now = LocalDateTime.ofInstant(clock.now(), ZoneOffset.UTC);
        for (LoanRow loan : mapper.findExpired(now, properties.getLending().getExpiryBatch())) {
            try {
                lending.expireLoan(loan.getLoanId());
            } catch (RuntimeException exception) {
                log.warn("Loan expiry failed for {}: {}", loan.getLoanId(), exception.getMessage());
            }
        }
    }

    private boolean workerEnabled() {
        return properties.getRole().isWorkerEnabled();
    }
}
