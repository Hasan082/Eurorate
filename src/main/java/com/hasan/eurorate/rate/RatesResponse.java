package com.hasan.eurorate.rate;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Map;

public record RatesResponse(
        String base,
        LocalDate requestDate,
        LocalDate date,
        Map<String, BigDecimal> rates
) {
}
