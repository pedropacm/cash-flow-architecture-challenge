package com.cashflow.consolidation.balance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class DailyTotalsTest {
    private static final LocalDate DATE = LocalDate.of(2026, 12, 16);

    @Test
    void addsSignedDebitsExactlyOnceAndPreservesDecimalPrecision() {
        var totals = DailyTotals.from(DATE, List.of(
                movement(DATE, "9007199254740993.00001", Movement.Nature.CREDIT),
                movement(DATE, "-9007199254740992.00000", Movement.Nature.DEBIT)));
        var balance = DailyBalance.calculate(DATE, new BigDecimal("-0.00002"), totals);

        assertThat(balance.credits()).isEqualByComparingTo("9007199254740993.00001");
        assertThat(balance.debits()).isEqualByComparingTo("-9007199254740992.00000");
        assertThat(balance.balance()).isEqualByComparingTo("0.99999");
    }

    @Test
    void carriesPreviousBalanceThroughAnEmptyDay() {
        var balance = DailyBalance.calculate(DATE, new BigDecimal("-10.55"), DailyTotals.from(DATE, List.of()));
        assertThat(balance.credits()).isEqualByComparingTo("0");
        assertThat(balance.debits()).isEqualByComparingTo("0");
        assertThat(balance.balance()).isEqualByComparingTo("-10.55");
    }

    @Test
    void rejectsPositiveDebitsNegativeCreditsAndZero() {
        for (var invalid : List.of(movement(DATE, "10", Movement.Nature.DEBIT),
                movement(DATE, "-10", Movement.Nature.CREDIT), movement(DATE, "0", Movement.Nature.CREDIT))) {
            assertThatThrownBy(() -> DailyTotals.from(DATE, List.of(invalid))).isInstanceOf(IllegalArgumentException.class);
        }
    }

    @Test
    void rejectsDuplicateMovementsAndMovementsFromOtherDates() {
        var valid = movement(DATE, "1", Movement.Nature.CREDIT);
        assertThatThrownBy(() -> DailyTotals.from(DATE, List.of(valid, valid))).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> DailyTotals.from(DATE, List.of(movement(DATE.plusDays(1), "1", Movement.Nature.CREDIT))))
                .isInstanceOf(IllegalArgumentException.class);
    }

    private static Movement movement(LocalDate date, String value, Movement.Nature nature) {
        return new Movement(UUID.randomUUID(), date, new BigDecimal(value), nature);
    }
}
