package com.cashflow.entries.entry;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.time.Instant;
import java.time.LocalDate;

public record FinancialDay(LocalDate date, Status status, @JsonProperty("closed_at") Instant closedAt) {
    public enum Status { OPEN, CLOSED }

    boolean isClosed() {
        return status == Status.CLOSED;
    }
}
