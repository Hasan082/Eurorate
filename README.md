# EuroRate

A small, production-minded REST API for **European Central Bank (ECB) euro foreign exchange reference rates**.
It imports rates from the ECB, stores them in PostgreSQL, and serves latest rates, historical rates, and currency conversion, with interactive Swagger documentation.

Project 1 of 20 in my Spring Boot portfolio.

## Status

- Import (daily + 90-day backfill): done
- REST API (latest, by date, history, convert): done
- Error handling (RFC 7807 `ProblemDetail`): done
- PostgreSQL + Flyway: done
- OpenAPI / Swagger UI: done
- Dockerfile, CI, deployment: planned

## Tech stack

Java 21, Spring Boot 4.2, Spring Web MVC, Spring Data JPA, PostgreSQL 17, Flyway, springdoc-openapi, Maven.

## Features

| Feature | Details |
|---|---|
| Daily import | Weekdays 16:30 Europe/Berlin (ECB publishes around 16:00 CET) |
| Startup import | Runs once when the app starts |
| 90-day backfill | Fills history from the ECB 90-day file on first run |
| Idempotent | A date already stored is skipped, so restarts never duplicate data |
| Latest / by date | If the date has no rates (weekend, holiday), the closest earlier date is returned |
| History | Per currency, date range, paged, newest first, page size capped at 100 |
| Conversion | Any currency to any currency via EUR, `BigDecimal`, 2 decimals, latest stored rates |
| Errors | Consistent `ProblemDetail` JSON for 400 / 404 / 500 |
| API docs | Swagger UI at `/docs`, OpenAPI JSON at `/v3/api-docs` |

## API

Base path: `/api/v1`. All endpoints are `GET`.

| Endpoint | Description |
|---|---|
| `/rates/latest` | Latest stored rates |
| `/rates/{date}` | Rates for a date (`yyyy-MM-dd`); falls back to the closest earlier date and returns both `requestDate` and `date` |
| `/rates/history?currency=USD&from=2026-10-01&to=2026-12-04&page=0&size=10` | Paged history for one currency (default size 10, max 100) |
| `/convert?amount=100&from=EUR&to=USD` | Convert an amount using the latest rates |

Examples:

```bash
curl http://localhost:8080/api/v1/rates/latest
curl http://localhost:8080/api/v1/rates/2026-11-05
curl "http://localhost:8080/api/v1/rates/history?currency=USD&from=2026-10-01&to=2026-12-04"
curl "http://localhost:8080/api/v1/convert?amount=100&from=EUR&to=USD"
```

Conversion formula: `result = amount × rate(to) ÷ rate(from)`, with `EUR = 1`, rounded `HALF_EVEN` to 2 decimals.
Amount must be greater than 0 and at most 1,000,000,000.

Error example (404):

```json
{
  "detail": "No rates on or before 2020-01-01",
  "status": 404,
  "title": "Not Found"
}
```

## API documentation (Swagger)

With the app running:

- Swagger UI: http://localhost:8080/docs
- OpenAPI JSON: http://localhost:8080/v3/api-docs

Use "Try it out" on any endpoint. The UI path is set by `springdoc.swagger-ui.path` in `application.properties`.
To disable the docs in production, set `springdoc.swagger-ui.enabled=false` and `springdoc.api-docs.enabled=false`.

## Architecture

Package by feature:

```
com.hasan.eurorate
├── rate/        entity, repository, RateService, RateController, DTOs
├── ecb/         ECB client, XML parser, import service, scheduler
├── conversion/  ConversionService, ConversionController, ConversionResponse
└── common/      Clock, scheduling, OpenAPI config, global exception handler, currency codes
```

Dependency direction: `ecb -> rate <- conversion`. The conversion feature only uses `RateService`, never the repository.

## How the import works

1. `EcbClient` downloads the XML (`RestClient` with connect/read timeouts).
2. `EcbXmlParser` parses it securely (see Security) into one `EcbSnapshot` per date.
3. `RateImportService.store(...)` skips a date that already exists, otherwise saves all its rows in one transaction.
4. The database has a unique key on `(rate_date, currency)` as a final safety net.

Two entry points:

- **Daily:** `importLatest()` downloads the small daily file.
- **Backfill:** `backfillHistory()` downloads the 90-day file and stores every missing date.

The scheduler runs once on startup, then on a weekday cron. Failures are logged and never stop the app.

`eurorate.import.backfill-on-startup`:

- `true` (first run): startup runs the 90-day backfill.
- `false` (normal): startup runs only the daily import.
- Set it to `true` again after the app was down for a long time, to fill the gap.

Even with `true`, restarts are safe: existing dates are skipped.

## Database

PostgreSQL. Flyway creates the **tables only**. You create the database and user once.

```sql
-- as a superuser, e.g. psql -U postgres
CREATE ROLE eurorate WITH LOGIN PASSWORD 'choose-a-local-password';
CREATE DATABASE eurorate OWNER eurorate;
CREATE DATABASE eurorate_test OWNER eurorate;
```

Table `exchange_rate`: `rate_date`, `currency`, `rate` (numeric), `fetched_at`, unique `(rate_date, currency)`.

Never commit real passwords. The password comes from an environment variable.

## Configuration

| Property | Purpose | Default |
|---|---|---|
| `spring.datasource.url` | JDBC URL | `jdbc:postgresql://localhost:5432/eurorate` |
| `spring.datasource.username` | DB user | `eurorate` |
| `spring.datasource.password` | DB password | `${DB_PASSWORD}` (env var) |
| `eurorate.ecb.url` | ECB daily XML | ECB `eurofxref-daily.xml` |
| `eurorate.ecb.history-url` | ECB 90-day XML | ECB `eurofxref-hist-90d.xml` |
| `eurorate.ecb.connect-timeout` | HTTP connect timeout | see `application.properties` |
| `eurorate.ecb.read-timeout` | HTTP read timeout | see `application.properties` |
| `eurorate.import.enabled` | Turn the scheduler on/off (tests set `false`) | `true` |
| `eurorate.import.cron` | Daily import cron | `0 30 16 * * MON-FRI` |
| `eurorate.import.backfill-on-startup` | Backfill on startup | `true` |
| `springdoc.swagger-ui.path` | Swagger UI address | `/docs` |

Any property can be overridden with an environment variable, for example `EURORATE_IMPORT_BACKFILL_ON_STARTUP=false`.

## Run locally

Requirements: JDK 21, Maven (wrapper included), PostgreSQL running locally.

```bash
export DB_PASSWORD='your-local-password'
./mvnw spring-boot:run
```

First start logs something like `Backfill finished: 64 dates in file, 1856 rows inserted`.
After that, set `eurorate.import.backfill-on-startup=false`.

Run tests:

```bash
./mvnw test
```

## Security

- **XML parsing (XXE):** DOCTYPE disallowed, secure processing on, no external DTD/schema, no XInclude, no entity expansion. Covered by a test with a malicious DOCTYPE.
- **Input checks:** currency codes validated (`[A-Z]{3}`), rates must be positive, at most 400 dates per file, duplicate dates and currencies rejected, conversion amount limited.
- **No raw input in error messages.**
- **Money:** `BigDecimal` only, never `double`.
- **Read-only API:** only `GET` endpoints; history page size capped at 100.
- **Secrets:** DB password from environment, never in git.
- **Errors:** generic 500 message, details only in server logs.

## What can go wrong

| Risk | Handling |
|---|---|
| ECB is down or slow | Timeouts; failure is logged, app keeps running; next cron retries |
| ECB sends a broken or malicious file | Parser rejects the whole file; nothing is saved |
| One date fails during backfill | Earlier dates stay saved; the next run fills the rest |
| App restarts | Existing dates skipped; unique key as backstop |
| Two instances run together | Unique key prevents duplicates (one may log an error). A scheduler lock is needed before multi-instance production |
| Long downtime | Run once with `backfill-on-startup=true` (covers up to 90 days) |
| Weekend/holiday date requested | Closest earlier date returned, both dates shown |
| Unknown currency or bad amount in `/convert` | 404 or 400 with a clear message |
| Very large page size | Capped at 100 |

## Tests

- Secure XML parser: sample file and XXE rejection.
- Application context and repository tests (PostgreSQL).
- Planned: `EcbClient` (MockRestServiceServer), `RateImportService`, `ConversionService`, controller tests, Testcontainers.

## Roadmap

- [x] OpenAPI / Swagger UI
- [ ] More tests (client, import, conversion, controllers)
- [ ] Dockerfile and `docker-compose`
- [ ] GitHub Actions CI
- [ ] Deploy (Render) and live demo link
- [ ] Rate limiting
- [ ] Scheduler lock for multiple instances, retry for failed daily import
- [ ] Next.js demo page

## Demo

Live demo and Swagger link: coming after deployment.