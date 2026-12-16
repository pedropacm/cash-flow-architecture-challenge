package com.cashflow.entries.entry;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.time.LocalDate;

public record CreateEntryRequest(
        @NotNull LocalDate date,
        @NotNull BigDecimal value,
        @NotNull EntryNature nature,
        @NotBlank String description
) {
}
