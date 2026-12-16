package com.cashflow.entries.entry;

import java.time.LocalDate;
import java.time.ZoneId;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.sql.init.dependency.DependsOnDatabaseInitialization;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

@Component
@DependsOnDatabaseInitialization
class FinancialCalendar {
    private final LocalDate startDate;
    private final ZoneId zone;

    FinancialCalendar(JdbcClient jdbc, @Value("${financial.start-date}") String start,
                      @Value("${financial.zone}") String zone) {
        this.startDate = LocalDate.parse(start);
        this.zone = ZoneId.of(zone);
        if (startDate.getYear() < 1 || startDate.isAfter(LocalDate.now(this.zone))) {
            throw new IllegalArgumentException("Financial start date must be a valid date no later than today");
        }
        jdbc.sql("""
                INSERT INTO financial_calendar (singleton, start_date, zone)
                SELECT true, :start, :zone
                WHERE NOT EXISTS (SELECT 1 FROM financial_entry WHERE date < :start)
                ON CONFLICT (singleton) DO NOTHING
                """).param("start", startDate).param("zone", zone).update();
        boolean matches = jdbc.sql("""
                SELECT start_date = :start AND zone = :zone FROM financial_calendar WHERE singleton
                """).param("start", startDate).param("zone", zone).query(Boolean.class).optional().orElse(false);
        if (!matches) {
            throw new IllegalStateException("Financial calendar differs from the stored calendar or would omit existing entries");
        }
    }

    LocalDate startDate() {
        return startDate;
    }

    ZoneId zone() {
        return zone;
    }

    void verify(String remoteCalendar) {
        if (remoteCalendar != null && !remoteCalendar.equals(startDate + "@" + zone.getId())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Financial calendars do not match");
        }
    }
}
