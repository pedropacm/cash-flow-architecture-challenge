package com.cashflow.consolidation.balance;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
class FinancialCalendar {
    private final LocalDate startDate;
    private final ZoneId zone;
    private final Clock clock;

    FinancialCalendar(@Value("${financial.start-date}") String start,
                      @Value("${financial.zone}") String zone, Clock clock) {
        this.startDate = LocalDate.parse(start);
        this.zone = ZoneId.of(zone);
        this.clock = clock;
        if (startDate.getYear() < 1 || startDate.isAfter(LocalDate.now(this.zone))) {
            throw new IllegalArgumentException("Financial start date must be a valid date no later than today");
        }
    }

    LocalDate startDate() {
        return startDate;
    }

    ZoneId zone() {
        return zone;
    }

    LocalDate today() {
        return clock.instant().atZone(zone).toLocalDate();
    }

    String reference() {
        return startDate + "@" + zone.getId();
    }
}
