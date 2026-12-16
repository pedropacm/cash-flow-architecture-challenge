package com.cashflow.consolidation.balance;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.boot.sql.init.dependency.DependsOnDatabaseInitialization;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
@DependsOnDatabaseInitialization
class BalanceStore {
    private final JdbcClient jdbc;
    private final ObjectMapper json;

    BalanceStore(JdbcClient jdbc, ObjectMapper json, FinancialCalendar calendar) {
        this.jdbc = jdbc;
        this.json = json;
        jdbc.sql("""
                INSERT INTO consolidation_progress (singleton, start_date, zone, next_date)
                VALUES (true, :start, :zone, :start) ON CONFLICT (singleton) DO NOTHING
                """).param("start", calendar.startDate()).param("zone", calendar.zone().getId()).update();
        boolean matches = jdbc.sql("""
                SELECT start_date = :start AND zone = :zone FROM consolidation_progress WHERE singleton
                """).param("start", calendar.startDate()).param("zone", calendar.zone().getId())
                .query(Boolean.class).single();
        if (!matches) {
            throw new IllegalStateException("Financial calendar differs from the stored calendar");
        }
    }

    Optional<LocalDate> pendingDate() {
        return jdbc.sql("""
                SELECT next_date FROM consolidation_progress
                WHERE singleton AND NOT EXISTS (SELECT 1 FROM consolidation_divergence)
                """).query(LocalDate.class).optional();
    }

    LocalDate lockProgress() {
        return jdbc.sql("SELECT next_date FROM consolidation_progress WHERE singleton FOR UPDATE")
                .query(LocalDate.class).single();
    }

    boolean isBlocked() {
        return jdbc.sql("SELECT EXISTS (SELECT 1 FROM consolidation_divergence)").query(Boolean.class).single();
    }

    Optional<DailyBalance> find(LocalDate date) {
        return jdbc.sql("SELECT * FROM daily_balance WHERE date = :date")
                .param("date", date).query(BalanceStore::readBalance).optional();
    }

    Optional<DailyBalance> findVerified(LocalDate date) {
        return jdbc.sql("""
                SELECT * FROM daily_balance
                WHERE date = :date
                  AND date < (SELECT next_date FROM consolidation_progress WHERE singleton)
                  AND NOT EXISTS (SELECT 1 FROM consolidation_divergence WHERE consolidation_divergence.date <= daily_balance.date)
                """).param("date", date).query(BalanceStore::readBalance).optional();
    }

    List<DailyBalance> findVerifiedPeriod(LocalDate from, LocalDate to) {
        return jdbc.sql("""
                SELECT * FROM daily_balance
                WHERE date BETWEEN :from AND :to
                  AND date < (SELECT next_date FROM consolidation_progress WHERE singleton)
                  AND NOT EXISTS (SELECT 1 FROM consolidation_divergence WHERE consolidation_divergence.date <= daily_balance.date)
                ORDER BY date
                """).param("from", from).param("to", to).query(BalanceStore::readBalance).list();
    }

    void insertIfAbsent(DailyBalance balance) {
        jdbc.sql("""
                INSERT INTO daily_balance (id, date, previous_balance, credits, debits, balance)
                VALUES (:id, :date, :previous, :credits, :debits, :balance) ON CONFLICT (date) DO NOTHING
                """).param("id", balance.id()).param("date", balance.date()).param("previous", balance.previousBalance())
                .param("credits", balance.credits()).param("debits", balance.debits())
                .param("balance", balance.balance()).update();
    }

    void advance(LocalDate next) {
        jdbc.sql("UPDATE consolidation_progress SET next_date = :next WHERE singleton").param("next", next).update();
    }

    void recordDivergence(LocalDate date, String reason, DailyBalance expected, DailyBalance actual) {
        jdbc.sql("""
                INSERT INTO consolidation_divergence (date, reason, expected, actual)
                VALUES (:date, :reason, CAST(:expected AS jsonb), CAST(:actual AS jsonb))
                ON CONFLICT (date) DO NOTHING
                """).param("date", date).param("reason", reason).param("expected", snapshot(expected))
                .param("actual", snapshot(actual)).update();
    }

    private String snapshot(DailyBalance balance) {
        try {
            return balance == null ? null : json.writeValueAsString(balance);
        } catch (JsonProcessingException error) {
            throw new IllegalStateException("Could not serialize divergence evidence", error);
        }
    }

    private static DailyBalance readBalance(ResultSet row, int index) throws SQLException {
        return new DailyBalance(row.getObject("id", UUID.class), row.getObject("date", LocalDate.class),
                row.getBigDecimal("previous_balance"), row.getBigDecimal("credits"), row.getBigDecimal("debits"),
                row.getBigDecimal("balance"));
    }
}
