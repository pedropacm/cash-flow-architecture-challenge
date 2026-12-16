package com.cashflow.consolidation.balance;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class ConsolidationRunnerTest {
    private static final LocalDate DATE = LocalDate.of(2026, 12, 16);
    private final FinancialCalendar calendar = mock(FinancialCalendar.class);
    private final BalanceStore store = mock(BalanceStore.class);
    private final BalanceWriter writer = mock(BalanceWriter.class);
    private final EntriesClient entries = mock(EntriesClient.class);
    private final ConsolidationRunner runner = new ConsolidationRunner(calendar, store, writer, entries,
            Duration.ZERO, Duration.ZERO);

    ConsolidationRunnerTest() {
        when(calendar.today()).thenReturn(DATE.plusDays(1));
    }

    @Test
    void stopsAfterTwoAdditionalAttemptsWithTheDateStillPending() {
        when(store.pendingDate()).thenReturn(Optional.of(DATE));
        when(entries.closeAndRead(eq(DATE), anyString())).thenThrow(new EntriesClient.Failure("Unavailable", true));
        runner.recover();
        verify(entries, times(3)).closeAndRead(eq(DATE), anyString());
        verifyNoInteractions(writer);
    }

    @Test
    void doesNotRetryPermanentAuthenticationFailure() {
        when(store.pendingDate()).thenReturn(Optional.of(DATE));
        when(entries.closeAndRead(eq(DATE), anyString())).thenThrow(new EntriesClient.Failure("Unauthorized", false));
        runner.recover();
        verify(entries).closeAndRead(eq(DATE), anyString());
        verifyNoInteractions(writer);
    }

    @Test
    void retriesTransientFailureAndOnlyThenPersists() {
        when(store.pendingDate()).thenReturn(Optional.of(DATE), Optional.of(DATE.plusDays(1)));
        when(entries.closeAndRead(eq(DATE), anyString())).thenThrow(new EntriesClient.Failure("Unavailable", true))
                .thenReturn(List.of());
        when(writer.persist(eq(DATE), any())).thenReturn(BalanceWriter.Result.VERIFIED);
        runner.recover();
        verify(entries, times(2)).closeAndRead(eq(DATE), anyString());
        verify(writer).persist(DATE, new DailyTotals(BigDecimal.ZERO, BigDecimal.ZERO));
    }
}
