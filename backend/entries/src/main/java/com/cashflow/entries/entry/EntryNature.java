package com.cashflow.entries.entry;

import com.fasterxml.jackson.annotation.JsonValue;

public enum EntryNature {
    CREDIT("CREDITO", 1),
    DEBIT("DEBITO", -1);

    private final String externalValue;
    private final int sign;

    EntryNature(String externalValue, int sign) {
        this.externalValue = externalValue;
        this.sign = sign;
    }

    @JsonValue
    public String externalValue() {
        return externalValue;
    }

    boolean acceptsSign(int valueSign) {
        return valueSign == sign;
    }
}
