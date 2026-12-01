package com.hasan.eurorate.rate;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.dao.DataIntegrityViolationException;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;


@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
public class ExchangeRateRepositoryTest {
    @Autowired
    private ExchangeRateRepository repository;

    @Test
    void savesRateAndFindByDateAndCurrency() {
        LocalDate date = LocalDate.of(2026, 11, 27);
        ExchangeRate rate = createRate(date, "USD", new BigDecimal("1.0850"));
        repository.saveAndFlush(rate);
        Optional<ExchangeRate> found = repository.findByRateDateAndCurrency(date, rate.getCurrency());
        assertThat(found).isPresent();
        assertThat(found.get().getCurrency()).isEqualTo("USD");
        assertThat(found.get().getRateDate()).isEqualTo(date);
    }

    @Test
    void duplicateDateAndCurrencyThrowsDataIntegrityViolation() {
        LocalDate date = LocalDate.of(2026, 11, 27);
        repository.saveAndFlush(createRate(date, "USD", new BigDecimal("1.0850")));
        ExchangeRate duplicate = createRate(date, "USD", new BigDecimal("1.0900"));
        assertThatThrownBy(() -> repository.saveAndFlush(duplicate)).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void zeroRateFailsCheckConstraints() {
        LocalDate date = LocalDate.of(2026, 11, 27);
        ExchangeRate zeroRate = createRate(date, "GBP", BigDecimal.ZERO);
        assertThatThrownBy(() -> repository.saveAndFlush(zeroRate)).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void returnsFridayRateWhenQueriedForSunday() {
        LocalDate friday = LocalDate.of(2026, 11, 27)
                .with(TemporalAdjusters.previousOrSame(DayOfWeek.FRIDAY));
        LocalDate sunday = friday.plusDays(2);
        repository.saveAndFlush(createRate(friday, "USD", new BigDecimal("1.0850")));

        Optional<ExchangeRate> result = repository.findFirstByCurrencyAndRateDateLessThanEqualOrderByRateDateDesc("USD", sunday);

        assertThat(result).isPresent();
        assertThat(result.get().getRateDate()).isEqualTo(friday);

    }


    @Test
    void returnsEmptyOptionalWhenQueriedBeforeAnyData() {
        LocalDate friday = LocalDate.of(2026, 11, 27);
        LocalDate beforeData = LocalDate.of(2026, 11, 20);

        repository.saveAndFlush(createRate(friday, "USD", new BigDecimal("1.0850")));

        Optional<ExchangeRate> result =
                repository.findFirstByCurrencyAndRateDateLessThanEqualOrderByRateDateDesc("USD", beforeData);

        assertThat(result).isEmpty();
    }


    private ExchangeRate createRate(LocalDate date, String currency, BigDecimal rateValue) {
        return new ExchangeRate(date, currency, rateValue, Instant.now());
    }


}
