package com.cashflow.entries.entry;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class EntryService {
    private final EntryStore store;
    private final Clock clock;
    private final ZoneId financialZone;
    private final long lockTimeoutMillis;

    EntryService(EntryStore store, Clock clock, @Value("${entries.financial-zone}") String financialZone,
                 @Value("${entries.lock-timeout}") Duration lockTimeout) {
        this.store = store;
        this.clock = clock;
        this.financialZone = ZoneId.of(financialZone);
        this.lockTimeoutMillis = lockTimeout.toMillis();
        if (lockTimeoutMillis <= 0 || lockTimeoutMillis > Integer.MAX_VALUE) {
            throw new IllegalArgumentException("Invalid PostgreSQL lock timeout");
        }
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public FinancialEntry create(UUID user, String key, CreateEntryRequest request) {
        if (key.length() > 128 || !key.matches("[!-~]+")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid Idempotency-Key");
        }

        var existing = store.findByKey(user, key);
        if (existing.isPresent()) {
            return replay(existing.get(), request);
        }

        validateDate(request.date());
        validateValue(request.value(), request.nature());
        if (request.description().indexOf('\0') >= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid entry description");
        }

        store.setLockTimeout(lockTimeoutMillis);
        store.ensureDay(request.date());
        FinancialDay day = store.lockDayForEntry(request.date());
        Instant now = clock.instant();
        if (day.isClosed() || request.date().isBefore(financialDate(now))) {
            // A concurrent creation can commit while this request waits for the day lock.
            return store.findByKey(user, key).map(entry -> replay(entry, request))
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.CONFLICT, "Financial day is no longer open"));
        }

        return store.insert(user, key, request, now)
                .orElseGet(() -> replay(store.findByKey(user, key).orElseThrow(), request));
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public FinancialDay close(LocalDate date) {
        validateDate(date);
        if (!date.isBefore(financialDate(clock.instant()))) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Financial day has not ended");
        }

        store.setLockTimeout(lockTimeoutMillis);
        store.ensureDay(date);
        FinancialDay day = store.lockDayForClosure(date);
        Instant now = clock.instant();
        if (!date.isBefore(financialDate(now))) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Financial day has not ended");
        }
        return day.isClosed() ? day : store.markClosed(date, now);
    }

    @Transactional(readOnly = true)
    public List<FinancialEntry> findClosedDayEntries(LocalDate date) {
        validateDate(date);
        if (!store.isClosed(date)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Financial day must be closed");
        }
        return store.findForDay(date);
    }

    @Transactional(readOnly = true)
    public FinancialEntry findEntry(UUID user, UUID id) {
        return store.findById(user, id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Financial entry not found"));
    }

    private LocalDate financialDate(Instant now) {
        return now.atZone(financialZone).toLocalDate();
    }

    private static FinancialEntry replay(FinancialEntry existing, CreateEntryRequest request) {
        if (!existing.matches(request)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Idempotency-Key was used with a different entry");
        }
        return existing;
    }

    private static void validateDate(LocalDate date) {
        if (date.getYear() < 1 || date.getYear() > 9999) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid financial date");
        }
    }

    static void validateValue(BigDecimal value, EntryNature nature) {
        if (!nature.acceptsSign(value.signum())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Value sign does not match entry nature");
        }
        // Keep the exact decimal within PostgreSQL numeric's supported range.
        if (value.scale() > 16_383 || (long) value.precision() - value.scale() > 131_072) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Value is outside the supported decimal range");
        }
    }
}
