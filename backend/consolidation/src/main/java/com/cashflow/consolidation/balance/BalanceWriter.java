package com.cashflow.consolidation.balance;

import java.math.BigDecimal;
import java.time.LocalDate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Service
class BalanceWriter {
    enum Result { VERIFIED, BLOCKED, DIVERGED }

    private final BalanceStore store;
    private final FinancialCalendar calendar;

    BalanceWriter(BalanceStore store, FinancialCalendar calendar) {
        this.store = store;
        this.calendar = calendar;
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Result persist(LocalDate date, DailyTotals totals) {
        LocalDate pending = store.lockProgress();
        if (store.isBlocked()) {
            return Result.BLOCKED;
        }
        if (date.isAfter(pending) || date.isBefore(calendar.startDate())) {
            throw new IllegalArgumentException("Cannot consolidate outside the chronological sequence");
        }

        BigDecimal previous = BigDecimal.ZERO;
        if (!date.equals(calendar.startDate())) {
            var prior = store.find(date.minusDays(1));
            if (prior.isEmpty()) {
                store.recordDivergence(date, "Previous daily balance is missing", null, store.find(date).orElse(null));
                return Result.DIVERGED;
            }
            previous = prior.get().balance();
        }

        DailyBalance expected = DailyBalance.calculate(date, previous, totals);
        if (date.equals(pending)) {
            store.insertIfAbsent(expected);
        }
        DailyBalance actual = store.find(date).orElse(null);
        if (!expected.matches(actual)) {
            store.recordDivergence(date, "Persisted daily balance differs from calculated result", expected, actual);
            return Result.DIVERGED;
        }
        if (date.equals(pending)) {
            store.advance(date.plusDays(1));
        }
        return Result.VERIFIED;
    }
}
