# 💶 EuroRate

**A fast, production-minded REST API for European Central Bank (ECB) euro exchange rates.**
Latest rates, full history and currency conversion, with a live interactive playground.

![Java](https://img.shields.io/badge/Java-21-orange)
![Spring Boot](https://img.shields.io/badge/Spring%20Boot-4.2-6DB33F)
![PostgreSQL](https://img.shields.io/badge/PostgreSQL-Neon-336791)
![Docker](https://img.shields.io/badge/Docker-ready-2496ED)
![Status](https://img.shields.io/badge/status-live-brightgreen)

> Project 1 of 20 in my Spring Boot portfolio.

---

## 🚀 Live demo

| | |
|---|---|
| **Swagger UI (try it now)** | https://eurorate.onrender.com/docs |
| Latest rates | https://eurorate.onrender.com/api/v1/rates/latest |
| Convert 100 EUR to USD | https://eurorate.onrender.com/api/v1/convert?amount=100&from=EUR&to=USD |

> The demo runs on free hosting. After 15 minutes without traffic it sleeps, so the **first request can take about a minute**. After that it responds fast.

---

## ✨ Why this project

Most exchange-rate demos stop at "call an API and print JSON". EuroRate is built the way a real back-end service is built:

- **Reliable data pipeline.** Rates are imported from the official ECB feed every weekday, stored in PostgreSQL, and never duplicated, even after restarts.
- **Correct money maths.** `BigDecimal` only (never `double`), explicit rounding rules, validated input.
- **Safe by design.** Hardened XML parsing (XXE protection), strict input validation, no raw input in error messages.
- **Clean errors.** Every failure returns a consistent RFC 7807 `ProblemDetail` JSON.
- **Documented and live.** Interactive Swagger UI, Dockerfile, managed PostgreSQL, auto-deploy on every push.

**Good fit for:** price display in multiple currencies, invoicing and reporting tools, dashboards, and learning or demo projects that need reliable euro reference rates.

---

## ⚡ Features

| Feature | Details |
|---|---|
| Daily import | Weekdays at 16:30 Europe/Berlin (ECB publishes around 16:00 CET) |
| Startup import | Runs once when the app starts |
| 90-day backfill | Fills history from the ECB 90-day file on the first run |
| Idempotent | A date already stored is skipped, so restarts never duplicate data |
| Latest / by date | A weekend or holiday date returns the closest earlier date, and tells you both dates |
| History | Per currency, date range, paged, newest first, page size capped at 100 |
| Conversion | Any currency to any currency via EUR, 2 decimals, latest stored rates |
| Errors | Consistent `ProblemDetail` JSON for 400 / 404 / 500 |
| API docs | Swagger UI at `/docs`, OpenAPI JSON at `/v3/api-docs` |

---

## 📡 API

Base path: `/api/v1`. All endpoints are `GET`.

| Endpoint | Description |
|---|---|
| `/rates/latest` | Latest stored rates (base currency EUR) |
| `/rates/{date}` | Rates for a date (`yyyy-MM-dd`). Falls back to the closest earlier date and returns both `requestDate` and `date` |
| `/rates/history?currency=USD&from=2026-10-01&to=2026-12-04&page=0&size=10` | Paged history for one currency (default size 10, max 100) |
| `/convert?amount=100&from=EUR&to=USD` | Convert an amount using the latest rates |

### Try it

```bash
curl https://eurorate.onrender.com/api/v1/rates/latest
curl https://eurorate.onrender.com/api/v1/rates/2026-11-05
curl "https://eurorate.onrender.com/api/v1/rates/history?currency=USD&from=2026-10-01&to=2026-12-04"
curl "https://eurorate.onrender.com/api/v1/convert?amount=100&from=EUR&to=GBP"
```

### Example response: latest rates

```json
{
  "base": "EUR",
  "requestDate": null,
  "date": "2026-12-04",
  "rates": {
    "AUD": 1.6444,
    "BRL": 6.1604,
    "CAD": 1.5412,
    "CHF": 0.9223,
    "...": "..."
  }
}
```

### Example response: conversion

```json
{
  "from": "EUR",
  "to": "GBP",
  "amount": 100,
  "rate": 0.834130,
  "result": 83.41,
  "rateDate": "2026-12-04"
}
```

Formula: `result = amount × rate(to) ÷ rate(from)`, with `EUR = 1`, rounded `HALF_EVEN` to 2 decimals.
The amount must be greater than 0 and at most 1,000,000,000.

### Example response: error (404)

```json
{
  "detail": "No rates on or before 2020-01-01",
  "status": 404,
  "title": "Not Found"
}
```

---

## 🧱 Tech stack

Java 21, Spring Boot 4.2, Spring Web MVC, Spring Data JPA, PostgreSQL, Flyway, springdoc-openapi, Maven, Docker.
Hosted on Render (app) and Neon (PostgreSQL).

---

## 🏗️ Architecture
Package by feature:

```
com.hasan.eurorate
├── rate/        entity, repository, RateService, RateController, DTOs
├── ecb/         ECB client, XML parser, import service, scheduler
├── conversion/  ConversionService, ConversionController, ConversionResponse
└── common/      Clock, scheduling, OpenAPI config, global exception handler, currency codes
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


Dependency direction: `ecb -> rate <- conversion`. The conversion feature only uses `RateService`, never the repository.

### How the import works

1. `EcbClient` downloads the XML (`RestClient` with connect and read timeouts).
2. `EcbXmlParser` parses it securely into one `EcbSnapshot` per date.
3. `RateImportService.store(...)` skips a date that already exists, otherwise saves all its rows in one transaction.
4. A unique key on `(rate_date, currency)` is the final safety net.

Two entry points:

- **Daily:** `importLatest()` downloads the small daily file.
- **Backfill:** `backfillHistory()` downloads the 90-day file and stores every missing date.

The scheduler runs once on startup, then on a weekday cron. Failures are logged and never stop the app.

`eurorate.import.backfill-on-startup`:

- `true` (first run): startup runs the 90-day backfill.
- `false` (normal): startup runs only the daily import.
- Set it to `true` again after a long downtime to fill the gap. Restarts stay safe because existing dates are skipped.

---

## 🔒 Security

- **XML parsing (XXE):** DOCTYPE disallowed, secure processing on, no external DTD or schema, no XInclude, no entity expansion. Covered by a test with a malicious DOCTYPE.
- **Input checks:** currency codes validated (`[A-Z]{3}`), rates must be positive, at most 400 dates per file, duplicate dates and currencies rejected, conversion amount limited.
- **No raw input in error messages.**
- **Money:** `BigDecimal` only, never `double`.
- **Read-only API:** only `GET` endpoints, history page size capped at 100.
- **Secrets:** database credentials come from environment variables, never from git.
- **Errors:** generic 500 message to clients, details only in server logs.
- **Container:** runs as a non-root user.

---

## 🛡️ Reliability: what can go wrong

| Risk | How it is handled |
|---|---|
| ECB is down or slow | Timeouts. The failure is logged, the app keeps running, the next cron retries |
| ECB sends a broken or malicious file | The parser rejects the whole file and nothing is saved |
| One date fails during backfill | Earlier dates stay saved, the next run fills the rest |
| App restarts | Existing dates are skipped, the unique key is the backstop |
| Two instances run together | The unique key prevents duplicates (one may log an error). A scheduler lock is needed before multi-instance production |
| Long downtime | Run once with `backfill-on-startup=true` (covers up to 90 days) |
| Weekend or holiday date requested | Closest earlier date returned, both dates shown |
| Unknown currency or bad amount in `/convert` | 404 or 400 with a clear message |
| Very large page size | Capped at 100 |

---

## 🛠️ Run locally

Requirements: JDK 21, Maven (wrapper included), PostgreSQL running locally.

**1. Create the database (once):**

```sql
-- as a superuser, e.g. psql -U postgres
CREATE ROLE eurorate WITH LOGIN PASSWORD 'choose-a-local-password';
CREATE DATABASE eurorate OWNER eurorate;
CREATE DATABASE eurorate_test OWNER eurorate;
```

Flyway creates the tables on startup. Table `exchange_rate`: `rate_date`, `currency`, `rate` (numeric), `fetched_at`, unique `(rate_date, currency)`.

**2. Start the app:**

```bash
export DB_PASSWORD='your-local-password'
./mvnw spring-boot:run
```

The first start logs something like `Backfill finished: 64 dates in file, 1856 rows inserted`.
After that, set `eurorate.import.backfill-on-startup=false`.

Swagger UI: http://localhost:8080/docs

**3. Run the tests:**

```bash
./mvnw test
```

Never commit real passwords.

---

## ⚙️ Configuration

| Property | Purpose | Default |
|---|---|---|
| `spring.datasource.url` | JDBC URL | `jdbc:postgresql://localhost:5432/eurorate` |
| `spring.datasource.username` | Database user | `eurorate` |
| `spring.datasource.password` | Database password | `${DB_PASSWORD}` (environment variable) |
| `server.port` | HTTP port | `${PORT:8080}` |
| `eurorate.ecb.url` | ECB daily XML | ECB `eurofxref-daily.xml` |
| `eurorate.ecb.history-url` | ECB 90-day XML | ECB `eurofxref-hist-90d.xml` |
| `eurorate.ecb.connect-timeout` | HTTP connect timeout | see `application.properties` |
| `eurorate.ecb.read-timeout` | HTTP read timeout | see `application.properties` |
| `eurorate.import.enabled` | Turn the scheduler on or off (tests set `false`) | `true` |
| `eurorate.import.cron` | Daily import cron | `0 30 16 * * MON-FRI` |
| `eurorate.import.backfill-on-startup` | Backfill on startup | `true` |
| `springdoc.swagger-ui.path` | Swagger UI address | `/docs` |

Any property can be overridden with an environment variable. Spring Boot drops dashes in the name, so `eurorate.import.backfill-on-startup` becomes `EURORATE_IMPORT_BACKFILLONSTARTUP`.

To disable the docs in production, set `springdoc.swagger-ui.enabled=false` and `springdoc.api-docs.enabled=false`.

---

## ☁️ Deployment

```
Client  ->  Render (Docker, Spring Boot)  ->  Neon (PostgreSQL)
                        ^
                        |  daily import from the ECB
```

- **App:** Render Web Service, Docker runtime (multi-stage `Dockerfile`, non-root user, JRE 21 image).
- **Database:** Neon serverless PostgreSQL. Render's free database expires after 30 days, so the data lives outside the app.
- **Migrations:** Flyway runs on startup.
- **Auto deploy:** every push to `main` triggers a new deploy.

### Environment variables (set in Render, never committed)

| Variable | Purpose |
|---|---|
| `SPRING_DATASOURCE_URL` | `jdbc:postgresql://<host>/<db>?sslmode=require` (direct, non-pooled host) |
| `SPRING_DATASOURCE_USERNAME` | Database user |
| `SPRING_DATASOURCE_PASSWORD` | Database password (secret) |
| `SERVER_FORWARD_HEADERS_STRATEGY` | `framework`, so HTTPS works behind Render's proxy |
| `PORT` | Set by Render. The app reads it through `server.port=${PORT:8080}` |
| `EURORATE_IMPORT_BACKFILLONSTARTUP` | `true` only for the first run to load about 90 days of history, then leave unset |

### Known limits of the free setup

- Cold start after sleep (about a minute).
- A sleeping service does not run the daily cron. On wake-up the startup import fetches the latest rates, so data can lag until then.
- Neon scales to zero after 5 minutes idle, so the first query after a pause can be slower.
- Free-tier terms change, so check the providers' pricing pages.

---

## ✅ Tests

- Secure XML parser: sample file and XXE rejection.
- Application context and repository tests (PostgreSQL).
- Planned: `EcbClient` (MockRestServiceServer), `RateImportService`, `ConversionService`, controller tests, Testcontainers.

---

## 🗺️ Roadmap

- [x] Import (daily and 90-day backfill)
- [x] REST API: latest, by date, history, convert
- [x] OpenAPI / Swagger UI
- [x] Dockerfile
- [x] Deployed to Render with Neon PostgreSQL
- [ ] More tests (client, import, conversion, controllers, Testcontainers)
- [ ] GitHub Actions CI
- [ ] Rate limiting
- [ ] Scheduler lock for multiple instances, retry for a failed daily import
- [ ] Next.js demo page

---

## 👤 Author

**Md Hasanuzzaman**, senior back-end engineer.
GitHub: [hasan082](https://github.com/hasan082) · Web: [enghasan.com](https://enghasan.com)

Open to back-end and API projects. If this is the kind of work you need, get in touch.