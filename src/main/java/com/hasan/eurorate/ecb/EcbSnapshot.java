package com.hasan.eurorate.ecb;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Map;
import java.util.Objects;

public record EcbSnapshot(LocalDate date, Map<String, BigDecimal> rates) {
    public EcbSnapshot {
        Objects.requireNonNull(date, "Date must not be null");
        Objects.requireNonNull(rates, "Rates must not be null");
        if(rates.isEmpty()) {
            throw new IllegalArgumentException("Rates must not be empty");
        }
        rates = Map.copyOf(rates);

    }
}
