package com.hasan.eurorate.conversion;

import com.hasan.eurorate.common.CurrencyCodes;
import com.hasan.eurorate.rate.RateNotFoundException;
import com.hasan.eurorate.rate.RateService;
import com.hasan.eurorate.rate.RatesResponse;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Map;

@Service
public class ConversionService {
    private static final String BASE_CURRENCY = "EUR";
    private static final BigDecimal MAX_AMOUNT = new BigDecimal("1000000000");
    private static final int RATE_SCALE = 6;
    private static final int MONEY_SCALE = 2;
    private final RateService rateService;

    public ConversionService(RateService rateService) {
        this.rateService = rateService;
    }

    public ConversionResponse convert(BigDecimal amount, String from, String to) {
        validateAmount(amount);
        String fromCode = CurrencyCodes.normalize(from);
        String toCode = CurrencyCodes.normalize(to);

        RatesResponse latest = rateService.getLatest();
        BigDecimal fromRate = rateOf(latest.rates(), fromCode);
        BigDecimal toRate = rateOf(latest.rates(), toCode);

        BigDecimal rate = toRate.divide(fromRate, RATE_SCALE, RoundingMode.HALF_EVEN);
        BigDecimal result = amount.multiply(toRate)
                .divide(fromRate, MONEY_SCALE, RoundingMode.HALF_EVEN);

        return new ConversionResponse(fromCode, toCode, amount, rate, result, latest.date());
    }

    private BigDecimal rateOf(Map<String, BigDecimal> rates, String fromCode) {
        if (BASE_CURRENCY.equals(fromCode)) {
            return BigDecimal.ONE;
        }
        BigDecimal rate = rates.get(fromCode);
        if (rate == null) {
            throw new RateNotFoundException("No rate for the currency " + fromCode);
        }
        return rate;
    }

    private void validateAmount(BigDecimal amount) {
        if (amount == null || amount.signum() <= 0) {
            throw new IllegalArgumentException("Amount cannot be negative");
        }
        if (amount.compareTo(MAX_AMOUNT) > 0) {
            throw new IllegalArgumentException("Amount cannot be greater than " + MAX_AMOUNT);
        }
    }
}











