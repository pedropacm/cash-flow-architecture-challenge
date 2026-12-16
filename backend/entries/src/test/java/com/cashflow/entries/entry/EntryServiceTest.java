package com.cashflow.entries.entry;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.web.server.ResponseStatusException;

class EntryServiceTest {
    private static final Instant NOW = Instant.parse("2026-12-16T03:00:00Z");
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 16);
    private static final UUID USER = UUID.randomUUID();
    private final EntryStore store = mock(EntryStore.class);
    private final Clock clock = mock(Clock.class);
    private final FinancialCalendar calendar = mock(FinancialCalendar.class);
    private final EntryService service = new EntryService(store, clock, calendar, Duration.ofSeconds(1));

    EntryServiceTest() {
        when(calendar.zone()).thenReturn(ZoneId.of("America/Sao_Paulo"));
        when(calendar.startDate()).thenReturn(TODAY.minusYears(1));
    }

    @Test
    void replaysTheSameDecimalAfterTheFinancialDayEnds() {
        var entry = new FinancialEntry(UUID.randomUUID(), USER, TODAY, NOW,
                new BigDecimal("1.00"), EntryNature.CREDIT, "Recebimento");
        when(store.findByKey(USER, "retry")).thenReturn(Optional.of(entry));

        var replay = service.create(USER, "retry", credit(TODAY, "1.0"));

        assertThat(replay).isSameAs(entry);
        var ordered = inOrder(store, clock);
        ordered.verify(store).findByKey(USER, "retry");
        verifyNoMoreInteractions(store, clock);
    }

    @Test
    void rejectsAnEntryThatBecameRetroactiveWhileWaitingForTheLock() {
        LocalDate yesterday = TODAY.minusDays(1);
        when(clock.instant()).thenReturn(NOW);
        when(store.lockDayForEntry(yesterday)).thenReturn(new FinancialDay(yesterday, FinancialDay.Status.OPEN, null));

        assertThatThrownBy(() -> service.create(USER, "key", credit(yesterday, "1.10")))
                .isInstanceOfSatisfying(ResponseStatusException.class, error ->
                        assertThat(error.getStatusCode().value()).isEqualTo(409));

        var ordered = inOrder(store, clock);
        ordered.verify(store).findByKey(USER, "key");
        ordered.verify(store).setLockTimeout(1000);
        ordered.verify(store).ensureDay(yesterday);
        ordered.verify(store).lockDayForEntry(yesterday);
        ordered.verify(clock).instant();
        ordered.verify(store).findByKey(USER, "key");
        verifyNoMoreInteractions(store, clock);
    }

    @Test
    void refusesClosureBeforeLocalMidnight() {
        var beforeMidnight = Clock.fixed(NOW.minusNanos(1), ZoneOffset.UTC);
        var localService = new EntryService(store, beforeMidnight, calendar, Duration.ofSeconds(1));

        assertThatThrownBy(() -> localService.close(TODAY.minusDays(1)))
                .isInstanceOfSatisfying(ResponseStatusException.class, error ->
                        assertThat(error.getStatusCode().value()).isEqualTo(409));
        verifyNoMoreInteractions(store);
    }

    @ParameterizedTest
    @ValueSource(strings = {"0", "-0.01", "1E+131072", "1E-16384"})
    void refusesInvalidCreditValues(String value) {
        assertThatThrownBy(() -> EntryService.validateValue(new BigDecimal(value), EntryNature.CREDIT))
                .isInstanceOfSatisfying(ResponseStatusException.class, error ->
                        assertThat(error.getStatusCode().value()).isEqualTo(400));
    }

    @Test
    void acceptsExactNegativeDecimalForDebit() {
        EntryService.validateValue(new BigDecimal("-1234567890.000000123456789"), EntryNature.DEBIT);
    }

    private static CreateEntryRequest credit(LocalDate date, String value) {
        return new CreateEntryRequest(date, new BigDecimal(value), EntryNature.CREDIT, "Recebimento");
    }
}
