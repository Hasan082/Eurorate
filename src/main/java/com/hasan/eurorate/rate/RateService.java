package com.hasan.eurorate.rate;


import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

@Service
@Transactional(readOnly = true)
public class RateService {
    private static final String BASE_CURRENCY = "EUR";
    private static final int MAX_PAGE_SIZE = 100;
    private static final Pattern CURRENCY_CODE = Pattern.compile("[A-Z]{3}");

    private final ExchangeRateRepository repository;

    public RateService(ExchangeRateRepository repository) {
        this.repository = repository;
    }

    public RatesResponse getLatest() {
        ExchangeRate newest = repository.findFirstByOrderByRateDateDesc()
                .orElseThrow(() -> new RateNotFoundException("No rates stored yet"));
        return buildResponse(null, newest.getRateDate());
    }

    public RatesResponse getByDate(LocalDate requested) {
        ExchangeRate closest = repository.findFirstByRateDateLessThanEqualOrderByRateDateDesc(requested)
                .orElseThrow(() -> new RateNotFoundException("No rates on or before " + requested));
        return buildResponse(requested, closest.getRateDate());
    }

    public Page<RateHistoryItem> getHistory(String currency, LocalDate from, LocalDate to, Pageable pageable) {
        String code = normalizeCurrency(currency);
        if (from.isAfter(to)) {
            throw new IllegalArgumentException("'from' must not be after 'to'");
        }
        Pageable safePage = PageRequest.of(
                pageable.getPageNumber(),
                Math.min(pageable.getPageSize(), MAX_PAGE_SIZE),
                Sort.by("rateDate").descending()
        );
        return repository.findByCurrencyAndRateDateBetween(code, from, to, safePage).map(
                r -> new RateHistoryItem(r.getRateDate(), r.getRate()));
    }


    private String normalizeCurrency(String currency) {
        if (currency == null) {
            throw new IllegalArgumentException("Currency cannot be null");
        }
        String code = currency.trim().toUpperCase(Locale.ROOT);
        if (!CURRENCY_CODE.matcher(code).matches()) {
            throw new IllegalArgumentException("Invalid currency code");
        }
        return code;
    }

    private RatesResponse buildResponse(LocalDate requested, LocalDate actual) {
        Map<String, BigDecimal> rates = new LinkedHashMap<>();
        for (ExchangeRate row : repository.findByRateDateOrderByCurrencyAsc(actual)) {
            rates.put(row.getCurrency(), row.getRate());
        }
        return new RatesResponse(BASE_CURRENCY, requested, actual, rates);
    }


}
