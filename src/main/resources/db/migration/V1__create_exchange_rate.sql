CREATE TABLE exchange_rate (
    id BIGSERIAL PRIMARY KEY,
    rate_date DATE NOT NULL,
    currency VARCHAR(3) NOT NULL,
    rate NUMERIC(19, 6) NOT NULL,
    fetched_at TIMESTAMP WITH TIME ZONE  NOT NULL,
    CONSTRAINT uk_exchange_rate_date_currency UNIQUE (rate_date, currency),
    CONSTRAINT ck_exchange_rate_positive CHECK(rate > 0),
    CONSTRAINT ck_exchange_rate_currency CHECK(currency = UPPER(currency) AND LENGTH(currency)=3)
);
CREATE INDEX idx_exchange_rate_currency_date ON exchange_rate (currency, rate_date);