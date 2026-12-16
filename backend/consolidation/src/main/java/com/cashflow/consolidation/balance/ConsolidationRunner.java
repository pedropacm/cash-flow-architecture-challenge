package com.cashflow.consolidation.balance;

import java.time.Duration;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.dao.RecoverableDataAccessException;
import org.springframework.dao.TransientDataAccessException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.CannotCreateTransactionException;

@Component
class ConsolidationRunner {
    private static final Logger log = LoggerFactory.getLogger(ConsolidationRunner.class);
    private final FinancialCalendar calendar;
    private final BalanceStore store;
    private final BalanceWriter writer;
    private final EntriesClient entries;
    private final List<Duration> retryDelays;

    ConsolidationRunner(FinancialCalendar calendar, BalanceStore store, BalanceWriter writer, EntriesClient entries,
                        @Value("${consolidation.first-retry-delay}") Duration firstDelay,
                        @Value("${consolidation.second-retry-delay}") Duration secondDelay) {
        if (firstDelay.isNegative() || secondDelay.isNegative()) {
            throw new IllegalArgumentException("Retry delays must be nonnegative");
        }
        this.calendar = calendar;
        this.store = store;
        this.writer = writer;
        this.entries = entries;
        this.retryDelays = List.of(firstDelay, secondDelay);
    }

    void recover() {
        LocalDate today = calendar.today();
        while (!Thread.currentThread().isInterrupted()) {
            var pending = store.pendingDate();
            if (pending.isEmpty() || !pending.get().isBefore(today) || !consolidate(pending.get())) {
                return;
            }
        }
    }

    private boolean consolidate(LocalDate date) {
        String correlationId = UUID.randomUUID().toString();
        try (var ignored = MDC.putCloseable("correlationId", correlationId)) {
            for (int attempt = 0; attempt <= retryDelays.size(); attempt++) {
                try {
                    // No transaction spans the HTTP exchange or retry delay.
                    var totals = DailyTotals.from(date, entries.closeAndRead(date, correlationId));
                    var result = writer.persist(date, totals);
                    if (result == BalanceWriter.Result.DIVERGED) {
                        log.error("Consolidation divergence for date {}; later processing is blocked", date);
                    }
                    return result == BalanceWriter.Result.VERIFIED;
                } catch (EntriesClient.Failure failure) {
                    if (!failure.isTransient()) {
                        log.error("Consolidation stopped at date {}: {}", date, failure.getMessage());
                        return false;
                    }
                    log.warn("Consolidation attempt {} failed for date {}: {}", attempt + 1, date, failure.getMessage());
                } catch (TransientDataAccessException | RecoverableDataAccessException |
                         DataAccessResourceFailureException | CannotCreateTransactionException failure) {
                    log.warn("Consolidation attempt {} failed for date {} due to database availability", attempt + 1, date);
                } catch (IllegalArgumentException failure) {
                    log.error("Consolidation stopped at date {}: {}", date, failure.getMessage());
                    return false;
                }

                if (attempt < retryDelays.size()) {
                    try {
                        Thread.sleep(retryDelays.get(attempt));
                    } catch (InterruptedException interrupted) {
                        Thread.currentThread().interrupt();
                        return false;
                    }
                }
            }
            log.error("Consolidation retries exhausted for date {}; the date remains pending", date);
            return false;
        }
    }
}
