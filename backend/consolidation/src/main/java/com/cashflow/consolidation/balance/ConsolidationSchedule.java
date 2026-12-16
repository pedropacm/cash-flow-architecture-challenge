package com.cashflow.consolidation.balance;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "consolidation.scheduler-enabled", matchIfMissing = true)
class ConsolidationSchedule {
    private final ConsolidationRunner runner;

    ConsolidationSchedule(ConsolidationRunner runner) {
        this.runner = runner;
    }

    @Scheduled(cron = "0 0 0 * * *", zone = "${financial.zone}")
    void closeAtMidnight() {
        runner.recover();
    }

    @Scheduled(fixedDelayString = "${consolidation.recovery-interval}")
    void recoverOnStartupAndPeriodically() {
        runner.recover();
    }
}
