# EuroRate

Daily euro foreign-exchange rates from the European Central Bank (ECB), stored with history and served through a REST API with currency conversion.

> **Status:** work in progress. The data pipeline (ECB import) and the REST API with currency conversion are working. Next: more history (90-day backfill), OpenAPI docs, tests for the service layer, PostgreSQL, and deployment.

**Live demo:** _coming soon (Render)._ The free tier sleeps after 15 minutes idle, so the first request can take about a minute.

## Features
| Feature | Status |
|---|---|
| Versioned database schema (Flyway) | Done |
| `ExchangeRate` entity and repository, with tests | Done |
| ECB HTTP client (timeouts, error mapping) | Done |
| ECB XML parser (secure, XXE-safe, tested) | Done |
| Daily import (idempotent, insert-if-absent) with startup catch-up | Done |
| `GET /api/v1/rates/latest`, `/rates/{date}`, `/rates/history` | Done |
| `GET /api/v1/convert?from=USD&to=GBP&amount=100` | Done |
| Consistent JSON errors (RFC 9457 `ProblemDetail`) | Done |
| 90-day history backfill | Planned |
| OpenAPI / Swagger docs | Planned |
| Tests for client, import, service and controllers | Planned |
| PostgreSQL + Testcontainers (before deploy) | Planned |
| Docker, CI, Render deploy | Planned |
| Next.js converter page | Planned |

## API
All endpoints are `GET` only: the data can only change through the ECB import.

| Endpoint | Description |
|---|---|
| `/api/v1/rates/latest` | Rates for the newest stored date |
| `/api/v1/rates/{date}` | Rates for `yyyy-MM-dd`. On weekends and holidays the closest **earlier** date is used |
| `/api/v1/rates/history?currency=USD&from=2026-11-01&to=2026-12-31&page=0&size=30` | One currency over a date range, newest first, paged (page size capped at 100) |
| `/api/v1/convert?from=USD&to=GBP&amount=100` | Converts an amount. Optional `&date=yyyy-MM-dd` |

Notes:
- Rates are **units of currency per 1 EUR**. `EUR` itself is treated as 1.
- `/rates/latest` and `/rates/{date}` return `base`, `requestedDate` (null for latest), `date` (the day the data is really from), and a `rates` map.
- `/convert` returns `from`, `to`, `amount`, `rate`, `result` (2 decimals, banker's rounding), and `date`.
- Conversion uses `BigDecimal` and one division, so rounding happens once.

Errors use the standard `ProblemDetail` JSON (`status`, `title`, `detail`):
| Status | When |
|---|---|
| 400 | Missing or invalid parameter, bad date format, invalid currency code, amount ≤ 0 or too large, `from` after `to` |
| 404 | No stored rates for the requested date or currency |
| 500 | Unexpected error (details are logged, never returned) |

## Tech stack
Java 21, Spring Boot 4.2, Spring Data JPA, Flyway, Bean Validation, Actuator, H2 (in-memory, PostgreSQL mode) for local development. PostgreSQL is planned before the first deploy.

## Architecture
Package-by-feature, with layers inside each feature:

```
com.hasan.eurorate
├── rate/         entity, repository, service, controller, DTOs
├── ecb/          ECB client, XML parser, import service, scheduler
├── conversion/   cross-rate conversion through EUR
└── common/       clock, scheduling, currency-code validation, error handling
```

```mermaid
flowchart LR
    S[Scheduler] --> I[RateImportService]
    I --> C[EcbClient]
    I --> P[EcbXmlParser]
    I --> R[(exchange_rate)]
    API[REST controllers] --> RS[RateService] --> R
    API --> CV[ConversionService] --> RS
```

`ecb → rate ← conversion`: the `rate` feature knows nothing about the ECB, so the data source can be replaced. `conversion` only talks to `RateService`, never to the database.

## How the import works
1. On startup and on weekdays at 16:30 Central European time (the ECB publishes at about 16:00 CET), the scheduler calls `RateImportService`.
2. The service fetches the ECB XML, parses it securely, and checks whether that date is already stored.
3. If not, it saves all rows in one transaction. If yes, it skips.
4. A failed run is logged and never stops the app. The next startup catches up.

## Database
Flyway owns the schema (`src/main/resources/db/migration`). Hibernate only validates it (`ddl-auto=validate`).

Table `exchange_rate`:
| Column | Type | Notes |
|---|---|---|
| `id` | `bigserial` | primary key |
| `rate_date` | `date` | |
| `currency` | `varchar(3)` | uppercase ISO code |
| `rate` | `numeric(19,6)` | units per 1 EUR, must be > 0 |
| `fetched_at` | `timestamp with time zone` | |

Constraints: `UNIQUE (rate_date, currency)`, `CHECK (rate > 0)`, `CHECK` uppercase 3-letter currency. Index on `(currency, rate_date)` for history and "closest earlier date" queries.

## Configuration
| Property | Meaning |
|---|---|
| `eurorate.ecb.url` | ECB daily XML feed URL |
| `eurorate.ecb.connect-timeout` | Max time to open the connection (e.g. `5s`) |
| `eurorate.ecb.read-timeout` | Max time to wait for data (e.g. `10s`) |
| `eurorate.import.cron` | Daily import schedule, Spring 6-field cron (default `0 30 16 * * MON-FRI`, Europe/Berlin) |
| `eurorate.import.enabled` | `false` turns the import off (used in tests; default on) |

## Run locally
Requirements: JDK 21.

```bash
./mvnw spring-boot:run
```
- App: http://localhost:8080
- Try it: http://localhost:8080/api/v1/rates/latest
- Health: http://localhost:8080/actuator/health
- H2 console: http://localhost:8080/h2-console (JDBC URL `jdbc:h2:mem:euroratedb`, user `eurorate`)
- On startup the app imports the latest ECB rates (about 29 currencies). H2 is in-memory, so data is reloaded on every start and only the newest day is present until the backfill is added.
- Optional: set `DB_PASSWORD`. A local-only default is used otherwise.

Run the tests:
```bash
./mvnw test
```

## What can go wrong
- **ECB is down, slow, or returns non-XML:** timeouts and clear errors; the failed run is logged and retried at the next startup or scheduled run.
- **The XML format changes:** the parser fails loudly with a clear error, and tests use a saved sample file.
- **Malicious XML (XXE):** DOCTYPE declarations are rejected by the parser, and a test proves it.
- **Bad rates (zero, negative, wrong case):** rejected by the parser and, as a second layer, by database `CHECK` constraints.
- **Duplicate imports:** the import skips a date that is already stored, and the unique key is the backstop if two runs race.
- **Weekends and holidays:** the ECB publishes no rate, so the import skips and lookups fall back to the closest earlier date and say which date was used.
- **Bad API input:** validated and answered with a clear 400; huge page sizes and huge amounts are capped.
- **Rounding errors in money:** `BigDecimal` only, with banker's rounding and a single division.
- **Two app instances run the job at once:** one fails on the unique key and is logged; a proper lock comes before production.
- **Schema drift:** `validate` stops the app at startup if the entity and table differ.
- **H2 differs from PostgreSQL:** the import uses portable queries only, and real PostgreSQL tests come before the deploy.

## Roadmap
1. ~~Repository with `@DataJpaTest`~~ Done
2. ~~ECB client and secure XML parser~~ Done
3. ~~Scheduled import with startup catch-up~~ Done
4. ~~REST API, conversion and error handling~~ Done
5. 90-day backfill, OpenAPI docs, more tests
6. PostgreSQL + Testcontainers, Docker, CI, Render deploy, Next.js page

## Demo script (for buyers)
1. Open `/api/v1/rates/latest` to see today's rates.
2. Convert 100 USD to GBP with `/api/v1/convert?from=USD&to=GBP&amount=100`.
3. Ask for a weekend date and see the fallback in `requestedDate` and `date`.
4. Send a wrong request (for example `currency=US`) and see the clean 400 error.

## Author
Md Hasanuzzaman, `hasan082` on GitHub.