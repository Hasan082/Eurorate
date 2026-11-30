package com.hasan.eurorate.rate;

import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Locale;
import java.util.Objects;


@Entity
@Table(name = "exchange_rate")
public class ExchangeRate {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "rate_date", nullable = false)
    private LocalDate rateDate;

    @Column(name = "currency", nullable = false, length = 3)
    private String currency;

    @Column(name = "rate", nullable = false, precision = 19, scale = 6)
    private BigDecimal rate;

    @Column(name = "fetched_at", nullable = false)
    private Instant fetchedAt;

    protected ExchangeRate() {
    }

    public ExchangeRate(LocalDate rateDate, String currency, BigDecimal rate, Instant fetchedAt) {
        this.rateDate = rateDate;
        this.currency = currency.toUpperCase(Locale.ROOT);
        this.rate = rate;
        this.fetchedAt = fetchedAt;
    }

    public Long getId() {
        return id;
    }

    public LocalDate getRateDate() {
        return rateDate;
    }

    public String getCurrency() {
        return currency;
    }

    public BigDecimal getRate() {
        return rate;
    }

    public Instant getFetchedAt() {
        return fetchedAt;
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) {
            return true;
        }
        if (!(obj instanceof ExchangeRate that)) return false;
        return Objects.equals(getRateDate(), that.getRateDate())
                && Objects.equals(getCurrency(), that.getCurrency());
    }

    @Override
    public int hashCode() {
        return Objects.hash(rateDate, currency);
    }


}
