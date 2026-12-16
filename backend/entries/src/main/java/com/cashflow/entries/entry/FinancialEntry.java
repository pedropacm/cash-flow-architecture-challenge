package com.cashflow.entries.entry;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public record FinancialEntry(
        UUID id,
        UUID user,
        LocalDate date,
        @JsonProperty("creation_date") Instant creationDate,
        BigDecimal value,
        EntryNature nature,
        String description
) {
    boolean matches(CreateEntryRequest request) {
        return date.equals(request.date())
                && value.compareTo(request.value()) == 0
                && nature == request.nature()
                && description.equals(request.description());
    }
}
