package com.cashflow.consolidation.balance;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

public record DailyBalance(UUID id, LocalDate date, BigDecimal previousBalance, BigDecimal credits,
                           BigDecimal debits, BigDecimal balance) {
    static DailyBalance calculate(LocalDate date, BigDecimal previous, DailyTotals totals) {
        return new DailyBalance(UUID.randomUUID(), date, previous, totals.credits(), totals.debits(),
                previous.add(totals.credits()).add(totals.debits()));
    }

    boolean matches(DailyBalance other) {
        return other != null && date.equals(other.date)
                && previousBalance.compareTo(other.previousBalance) == 0
                && credits.compareTo(other.credits) == 0
                && debits.compareTo(other.debits) == 0
                && balance.compareTo(other.balance) == 0;
    }
}
