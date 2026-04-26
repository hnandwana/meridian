# Meridian - Usage Tracking & Billing Engine

A multi-tenant backend service that tracks API usage, enforces rate limits in real time, and generates monthly billing records.

Built with **Java 21 · Spring Boot 3.5 · PostgreSQL 16 · Redis 7**

---

## Quick start

```bash
git clone <repo-url>
cd meridian
cp .env.example .env         # edit DB_PASSWORD in .env
docker-compose up --build
```

Verify:

```bash
curl http://localhost:8080/actuator/health
```

Expected: `{"status":"UP"}` with `db` and `redis` both showing UP.

Open **http://localhost:8080/swagger-ui.html** to explore the API interactively.

---

## What it does

- **Tenant management** - create tenants and assign them to a plan (Starter / Growth / Enterprise)
- **Usage ingestion** - record every API call a tenant makes, with real-time rate limit enforcement
- **Rate limiting** - per-minute and per-day hard limits via Redis, returns HTTP 429 when exceeded
- **Usage queries** - paginated event history and aggregated monthly summary with Redis caching
- **Monthly billing** - scheduled job generates finalized billing records with overage charges

### Two types of limits

| Limit | Enforcement | What happens at limit |
|---|---|---|
| Per-minute, per-day | Hard, real-time via Redis | Gateway blocks the request (HTTP 429) |
| Monthly quota | Soft, calculated at billing time | Tenant is charged overage rate per extra request |

---

## Running locally

### Prerequisites

- **Docker and Docker Compose** - required for running the app
- **Java 21** - required only if you want to run tests

### Setup

1. Copy the example env file:

```bash
cp .env.example .env
```

The defaults in `.env.example` work for local development. Edit `DB_PASSWORD` if you want a custom password.

2. Start everything:

```bash
docker-compose up --build
```

This starts PostgreSQL, Redis, RedisInsight, and the application. Flyway runs all migrations automatically on startup.

3. Verify health:

```bash
curl http://localhost:8080/actuator/health
```

### Useful URLs

| URL | What it is |
|---|---|
| http://localhost:8080/swagger-ui.html | Interactive API docs - try all endpoints here |
| http://localhost:8080/actuator/health | Health check (DB + Redis status) |
| http://localhost:8001 | RedisInsight - Redis GUI for inspecting keys |

**RedisInsight first-time setup:** Click "Add Redis Database", host: `redis`, port: `6379`, Connect.

### Stopping and resetting

```bash
docker-compose down          # stop everything, keep data
docker-compose down -v       # stop everything and wipe all data (fresh start)
```

---

## Running tests

Requires **Java 21** and **Docker** on the host machine. Tests spin up isolated PostgreSQL and Redis containers automatically via Testcontainers, no manual setup needed.

```bash
# Mac / Linux / Windows (Git Bash)
./mvnw test

# Windows (PowerShell)
mvn test
```

### What the tests cover

- **Unit tests** - service logic with Mockito mocks (TenantServiceTest, UsageServiceTest)
- **Integration tests** - full HTTP to service to DB flow against real Postgres and Redis (TenantControllerIT, UsageControllerIT, UsageSummaryControllerIT, BillingServiceIT)
- **Rate limiter concurrency test** - 50 threads hit the same tenant simultaneously, asserts exactly 20 are accepted for a Starter plan (RedisFixedWindowRateLimiterIT)
- **Cache tests** - verifies TTL strategy: 1-day for closed months, 60s for current month (SummaryCacheIT)

---

## API overview

All endpoints are under `/api/v1`. Full interactive docs at `/swagger-ui.html`.

### Tenants

```
POST   /api/v1/tenants                      Create a tenant
GET    /api/v1/tenants/{id}                 Get tenant details
PATCH  /api/v1/tenants/{id}                 Update name or plan
GET    /api/v1/tenants/{id}/plan            Get plan and limits
```

### Usage

```
POST   /api/v1/tenants/{id}/usage                         Record a usage event (returns rate limit status)
GET    /api/v1/tenants/{id}/usage?from=2025-08-01&to=...  List events (paginated)
GET    /api/v1/tenants/{id}/usage/summary?month=2025-08   Monthly summary (cached)
```

### Billing

```
POST   /actuator/billing/run?month=2025-08   Trigger billing job manually
```

The job also runs automatically at **00:00 UTC on the 1st of every month**, processing the previous calendar month.

### Plan tiers

| Plan | Req/min | Req/day | Monthly included | Overage rate |
|---|---:|---:|---:|---:|
| `STARTER` | 20 | 1,000 | 25,000 | $0.002/req |
| `GROWTH` | 100 | 10,000 | 200,000 | $0.001/req |
| `ENTERPRISE` | 500 | 100,000 | 1,000,000 | $0.0005/req |

### Error responses

All errors follow a consistent shape:

```json
{
  "code": "not_found",
  "message": "Tenant not found: 550e8400-..."
}
```

---

## Project structure

```
src/main/java/io/superfans/meridian/
├── common/          # Exception handling, global config
├── plan/            # Plan entity and reference data
├── tenant/          # Tenant CRUD
├── usage/
│   ├── ratelimit/   # RateLimiter interface + Redis implementation
│   ├── summary/     # Monthly summary service and cache
│   └── dto/         # Request/response DTOs
├── billing/         # Billing job, scheduler, actuator endpoint
└── validation/      # Custom @ValidPlan constraint
```

---

## Database schema

```
plans
 └── id, code, requests_per_minute, requests_per_day,
     included_monthly_requests, overage_rate_usd

tenants
 └── id, name, plan_id (FK -> plans), created_at, updated_at

usage_events
 └── id, tenant_id (FK -> tenants), endpoint, method,
     response_status, response_time_ms, bytes_transferred,
     called_at, recorded_at, accepted

billing_records
 └── id, tenant_id, month, plan_code, accepted_requests,
     included_requests, overage_requests, overage_charge_usd,
     job_run_id, created_at
     UNIQUE (tenant_id, month)

billing_job_runs
 └── id, month, started_at, finished_at, status,
     tenants_total, tenants_succeeded, tenants_failed, error_summary
```

Migrations managed by Flyway (`src/main/resources/db/migration`).

Key index: `(tenant_id, called_at DESC)` on `usage_events` - serves both list and summary queries directly.

---

## Rate limiting - how it works

Redis fixed-window counter. Two keys per tenant:
- `rl:{tenantId}:m:{epochMinute}` - per-minute counter, TTL 60s
- `rl:{tenantId}:d:{epochDay}` - per-day counter, TTL 24h

Each request atomically increments both keys via Redis `INCR`. If either exceeds the plan limit, the request is rejected with HTTP 429 but the event is still saved. Redis `INCR` is atomic so there are no race conditions under concurrent requests from the same tenant. If Redis is unreachable, all requests are allowed and the outage is logged (fail-open).

---

## Known limitations

These work correctly for the assessment scope but would be improved in production:

- **`findAll()` loads all tenants into memory.** Fine for hundreds of tenants, not for hundreds of thousands. Fix: paginate the query.
- **No authentication.** All endpoints are open. A real deployment would need API key validation or OAuth.
- **No retry on failed tenant billing.** If a tenant fails during the billing run, it is skipped until the next run or a manual trigger.
- **Plan changes do not invalidate the summary cache.** If a tenant changes plan mid-month, the cached summary may show the old included quota for up to 60 seconds. The next cache miss corrects it automatically.

---

## Environment variables

Defined in `.env` (not committed). Copy `.env.example` to get started.

| Variable | Default | Description |
|---|---|---|
| `DB_NAME` | `meridian` | PostgreSQL database name |
| `DB_USER` | `meridian` | PostgreSQL username |
| `DB_PASSWORD` | - | PostgreSQL password |
| `REDIS_HOST` | `redis` | Redis hostname (use `redis` for Docker Compose) |
| `REDIS_PORT` | `6379` | Redis port |

