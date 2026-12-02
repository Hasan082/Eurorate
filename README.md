# EuroRate

Daily euro foreign-exchange rates from the European Central Bank (ECB), stored with history and served through a REST API with currency conversion.

> **Status:** work in progress. Database, entity, repository, ECB client and secure XML parser are done. The PostgreSQL switch, import and API are next.

**Live demo:** _coming soon (Render)._ The free tier sleeps after 15 minutes idle, so the first request can take about a minute.

## Features
| Feature | Status |
|---|---|
| Versioned database schema (Flyway) | Done |
| `ExchangeRate` entity and repository, with tests | Done |
| ECB HTTP client (timeouts, error mapping) | Done |
| ECB XML parser (secure, XXE-safe, tested) | Done |
| PostgreSQL via Docker Compose | Next |
| Scheduled daily import (idempotent upsert) | Planned |
| `GET /api/v1/rates/latest`, `/rates/{date}`, `/rates/history` | Planned |
| `GET /api/v1/convert?from=USD&to=GBP&amount=100` | Planned |
| Next.js converter page | Planned |

## Tech stack
Java 21, Spring Boot 4.2, Spring Data JPA, Flyway, Bean Validation, Actuator, H2 (in-memory, PostgreSQL mode) for local development. PostgreSQL is planned before the import service.

## Architecture
Package-by-feature, with layers inside each feature:

```
com.hasan.eurorate
├── rate/         entity, repository, service, controller, DTOs
├── ecb/          ECB client, config and XML parser done; import, scheduler planned
├── conversion/   cross-rate conversion through EUR                    (planned)
└── common/       error handling, shared config                        (planned)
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

`ecb → rate ← conversion`: the `rate` feature knows nothing about the ECB, so the data source can be replaced.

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

## Run locally
Requirements: JDK 21.

```bash
./mvnw spring-boot:run
```
- App: http://localhost:8080
- Health: http://localhost:8080/actuator/health
- H2 console: http://localhost:8080/h2-console (JDBC URL `jdbc:h2:mem:euroratedb`, user `eurorate`)
- Optional: set `DB_PASSWORD`. A local-only default is used otherwise.

Run the tests:
```bash
./mvnw test
```

## What can go wrong
- **ECB is down, slow, or returns non-XML:** use timeouts, keep the last good data, and report a clear error.
- **The XML format changes:** the parser fails loudly with a clear error, and tests use a saved sample file.
- **Malicious XML (XXE):** DOCTYPE declarations are rejected by the parser, and a test proves it.
- **Bad rates (zero, negative, wrong case):** rejected by the parser and, as a second layer, by database `CHECK` constraints.
- **Duplicate imports:** the unique key plus an upsert makes the daily job safe to run twice.
- **Weekends and holidays:** the ECB publishes no rate, so lookups fall back to the closest earlier date and say which date was used.
- **Two app instances run the job at once:** to be handled before production.
- **Schema drift:** `validate` stops the app at startup if the entity and table differ.

## Roadmap
1. ~~Repository with `@DataJpaTest`~~ Done
2. ~~ECB client and secure XML parser~~ Done
3. Switch to PostgreSQL, then idempotent import and scheduler
4. REST API and conversion
5. Docker, CI, Render deploy, Next.js page

## Demo script (for buyers)
1. Open `/api/v1/rates/latest` to see today's rates.
2. Convert 100 USD to GBP with `/api/v1/convert`.
3. Ask for a weekend date and see the fallback.

## Author
Md Hasanuzzaman, `hasan082` on GitHub.