package com.cashflow.consolidation.balance;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

record Movement(UUID id, LocalDate date, BigDecimal value, Nature nature) {
    enum Nature {
        @JsonProperty("CREDITO") CREDIT,
        @JsonProperty("DEBITO") DEBIT
    }
}
