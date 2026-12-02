package com.hasan.eurorate.rate;

import java.math.BigDecimal;
import java.time.LocalDate;

public record RateHistoryItem(
        LocalDate date, BigDecimal rate
) {

}
