package com.cashflow.consolidation.balance;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import java.util.UUID;

record DailyTotals(BigDecimal credits, BigDecimal debits) {
    static DailyTotals from(LocalDate date, List<Movement> movements) {
        BigDecimal credits = BigDecimal.ZERO;
        BigDecimal debits = BigDecimal.ZERO;
        var seen = new HashSet<UUID>();
        for (Movement movement : movements) {
            if (movement == null || !date.equals(movement.date()) || movement.id() == null || !seen.add(movement.id())
                    || movement.value() == null || movement.nature() == null) {
                throw new IllegalArgumentException("Invalid or duplicate movement in closed day response");
            }
            if (movement.nature() == Movement.Nature.CREDIT && movement.value().signum() > 0) {
                credits = credits.add(movement.value());
            } else if (movement.nature() == Movement.Nature.DEBIT && movement.value().signum() < 0) {
                debits = debits.add(movement.value());
            } else {
                throw new IllegalArgumentException("Movement value sign does not match its nature");
            }
        }
        return new DailyTotals(credits, debits);
    }
}
