package com.hasan.eurorate.rate;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface ExchangeRateRepository extends JpaRepository<ExchangeRate, Long> {
        List<ExchangeRate> findByRateDateOrderByCurrencyAsc(LocalDate rateDate);
        Optional<ExchangeRate> findByRateDateAndCurrency(LocalDate rateDate, String currency);
        Optional<ExchangeRate> findFirstByCurrencyAndRateDateLessThanEqualOrderByRateDateDesc(String currency, LocalDate rateDate);
        boolean existsByRateDate(LocalDate rateDate);

        Optional<ExchangeRate> findFirstByOrderByRateDateDesc();
        Optional<ExchangeRate> findFirstByRateDateLessThanEqualOrderByRateDateDesc(LocalDate rateDate);
        Page<ExchangeRate> findByCurrencyAndRateDateBetween(
                String currency, LocalDate from, LocalDate to, Pageable pageable
                );
}
