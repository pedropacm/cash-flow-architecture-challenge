package com.cashflow.entries.entry;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class EntryStore {
    private final JdbcClient jdbc;

    EntryStore(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    void setLockTimeout(long millis) {
        jdbc.sql("SELECT set_config('lock_timeout', :timeout, true)")
                .param("timeout", millis + "ms").query(String.class).single();
    }

    Optional<FinancialEntry> findByKey(UUID user, String key) {
        return jdbc.sql("SELECT * FROM financial_entry WHERE user_id = :user AND idempotency_key = :key")
                .param("user", user).param("key", key).query(EntryStore::readEntry).optional();
    }

    Optional<FinancialEntry> findById(UUID user, UUID id) {
        return jdbc.sql("SELECT * FROM financial_entry WHERE user_id = :user AND id = :id")
                .param("user", user).param("id", id).query(EntryStore::readEntry).optional();
    }

    void ensureDay(LocalDate date) {
        jdbc.sql("INSERT INTO financial_day (date) VALUES (:date) ON CONFLICT (date) DO NOTHING")
                .param("date", date).update();
    }

    FinancialDay lockDayForEntry(LocalDate date) {
        return jdbc.sql("SELECT * FROM financial_day WHERE date = :date FOR SHARE")
                .param("date", date).query(EntryStore::readDay).single();
    }

    FinancialDay lockDayForClosure(LocalDate date) {
        return jdbc.sql("SELECT * FROM financial_day WHERE date = :date FOR UPDATE")
                .param("date", date).query(EntryStore::readDay).single();
    }

    FinancialDay markClosed(LocalDate date, Instant now) {
        return jdbc.sql("""
                UPDATE financial_day SET status = 'CLOSED', closed_at = :now WHERE date = :date
                RETURNING *
                """)
                .param("date", date).param("now", now.atOffset(ZoneOffset.UTC))
                .query(EntryStore::readDay).single();
    }

    Optional<FinancialEntry> insert(UUID user, String key, CreateEntryRequest request, Instant now) {
        return jdbc.sql("""
                INSERT INTO financial_entry (id, user_id, date, creation_date, value, nature, description, idempotency_key)
                VALUES (:id, :user, :date, :now, :value, :nature, :description, :key)
                ON CONFLICT (user_id, idempotency_key) DO NOTHING
                RETURNING *
                """)
                .param("id", UUID.randomUUID()).param("user", user).param("key", key)
                .param("date", request.date()).param("now", now.atOffset(ZoneOffset.UTC))
                .param("value", request.value()).param("nature", request.nature().name())
                .param("description", request.description()).query(EntryStore::readEntry).optional();
    }

    boolean isClosed(LocalDate date) {
        return jdbc.sql("SELECT status = 'CLOSED' FROM financial_day WHERE date = :date")
                .param("date", date).query(Boolean.class).optional().orElse(false);
    }

    List<FinancialEntry> findForDay(LocalDate date) {
        return jdbc.sql("SELECT * FROM financial_entry WHERE date = :date ORDER BY id")
                .param("date", date).query(EntryStore::readEntry).list();
    }

    private static FinancialEntry readEntry(ResultSet result, int row) throws SQLException {
        return new FinancialEntry(result.getObject("id", UUID.class), result.getObject("user_id", UUID.class),
                result.getObject("date", LocalDate.class),
                result.getObject("creation_date", OffsetDateTime.class).toInstant(),
                result.getBigDecimal("value"), EntryNature.valueOf(result.getString("nature")),
                result.getString("description"));
    }

    private static FinancialDay readDay(ResultSet result, int row) throws SQLException {
        OffsetDateTime closedAt = result.getObject("closed_at", OffsetDateTime.class);
        return new FinancialDay(result.getObject("date", LocalDate.class),
                FinancialDay.Status.valueOf(result.getString("status")), closedAt == null ? null : closedAt.toInstant());
    }
}
