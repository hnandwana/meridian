# Meridian — Usage Tracking & Billing Engine

A multi-tenant backend service that tracks API usage, enforces rate limits in real time, and generates monthly billing records.

Built with **Java 21 · Spring Boot 3.5 · PostgreSQL 16 · Redis 7**

---

## What it does

- **Tenant management** — create tenants and assign them to a plan (Starter / Growth / Enterprise)
- **Usage ingestion** — record every API call a tenant makes, with real-time rate limit enforcement
- **Rate limiting** — per-minute and per-day hard limits via Redis; returns HTTP 429 when exceeded
- **Usage queries** — paginated event history and aggregated monthly summary with Redis caching
- **Monthly billing** — background job that runs on the 1st of each month and generates finalized billing records

---

## Running locally

### Prerequisites

- Docker and Docker Compose — that's it. Java is not required on your machine; the app builds inside Docker.

### Setup

1. Copy the example env file and fill in your values:

```bash
cp .env.example .env
```

Edit `.env` and set your `DB_PASSWORD`. Everything else can stay as-is for local development.

2. Start everything:

```bash
docker-compose up --build
```

This starts PostgreSQL, Redis, RedisInsight, and the app. Flyway runs migrations automatically on startup.

3. Verify the app is healthy:

```bash
curl http://localhost:8080/actuator/health
```

Expected response: `{"status":"UP"}` with both `db` and `redis` components showing UP.

### Useful URLs

| URL | What it is |
|---|---|
| `http://localhost:8080/swagger-ui.html` | Interactive API docs |
| `http://localhost:8080/actuator/health` | Health check |
| `http://localhost:8001` | RedisInsight — Redis GUI |

---

## Running tests

Requires **Java 21** and Docker. Tests spin up isolated PostgreSQL and Redis containers automatically via Testcontainers — no local services needed.

```bash
# Mac / Linux / Windows (Git Bash)
./mvnw test

# Windows (PowerShell)
mvn test
```

---

## API overview

All endpoints are under `/api/v1`. Full interactive docs at `/swagger-ui.html`.

**Tenants**

```
POST   /api/v1/tenants                      Create a tenant
GET    /api/v1/tenants/{id}                 Get tenant details
PATCH  /api/v1/tenants/{id}                 Update name or plan
GET    /api/v1/tenants/{id}/plan            Get plan and limits
```

**Usage**

```
POST   /api/v1/tenants/{id}/usage                         Record a usage event
GET    /api/v1/tenants/{id}/usage?from=2025-08-01&to=...  List events (paginated)
GET    /api/v1/tenants/{id}/usage/summary?month=2025-08   Monthly summary (cached)
```

**Billing**

```
POST   /actuator/billing/run?month=2025-08   Trigger billing job manually
```

### Plan tiers

| Plan | Req/min | Req/day | Monthly included | Overage rate |
|---|---:|---:|---:|---:|
| `STARTER` | 20 | 1,000 | 25,000 | $0.002/req |
| `GROWTH` | 100 | 10,000 | 200,000 | $0.001/req |
| `ENTERPRISE` | 500 | 100,000 | 1,000,000 | $0.0005/req |

### Error response shape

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

## Environment variables

Defined in `.env` (not committed). Copy `.env.example` to get started.

| Variable | Description |
|---|---|
| `DB_NAME` | PostgreSQL database name |
| `DB_USER` | PostgreSQL username |
| `DB_PASSWORD` | PostgreSQL password |
| `REDIS_HOST` | Redis hostname (use `redis` for Docker Compose) |
| `REDIS_PORT` | Redis port |

---

## Known limitations

Things that work correctly for this scope but would be improved in a production system:

**Billing job runs on every app instance.** Spring's `@Scheduled` fires in every running instance. The unique constraint on `(tenant_id, month)` prevents duplicate records, but the job would still run redundantly. Fix: ShedLock or a Kubernetes CronJob calling the manual trigger endpoint.

**`findAll()` in the billing job.** All tenants are loaded into memory at once. Fine for hundreds of tenants, not for hundreds of thousands. Fix: paginate the tenant query and process in batches.

**No authentication.** All endpoints are open. A real deployment would need API key validation or OAuth on every endpoint.

**No retry on per-tenant billing failure.** If a tenant fails during a billing run, it is logged and skipped until the next run or a manual trigger. Fix: a dead-letter queue or a separate retry job.

---

## Design decisions

### Rate limiter — Redis data structure and algorithm

**Algorithm:** Fixed-window counter. Two Redis keys per tenant:
- `rl:{tenantId}:m:{epochMinute}` — per-minute counter, TTL 60s
- `rl:{tenantId}:d:{epochDay}` — per-day counter, TTL 24h

Each request atomically increments both counters via Redis `INCR`. The TTL is set only on the first hit (`count == 1`) so it expires naturally at the window boundary without needing a reset job.

**Why fixed-window over sliding-window:** Simpler to implement, one atomic operation per counter, and the plan limits (20/min, 100/min) are coarse enough that the boundary-burst problem of fixed windows is not a real concern here.

**Why Redis `INCR` over a DB row:** `INCR` is atomic — no race conditions under concurrent requests from the same tenant. A database row would require a transaction with a SELECT + UPDATE, which doesn't scale under high concurrency.

**Fail-open:** If Redis is unreachable, all requests are allowed and the outage is logged. Rate limiting is an availability protection — taking the platform down because Redis is down would be worse than briefly allowing excess traffic.

### Summary cache — invalidation strategy

Monthly summaries are cached in Redis with two TTLs:
- **Current month:** 60-second TTL. Data is still arriving, so staleness is bounded to 60 seconds.
- **Past months:** 1-day TTL. Once a month closes, the data is immutable. Recomputing the summary is cheap (six indexed queries), so a long TTL adds little value. One day is enough to absorb burst traffic after the billing job pre-warms the cache.

**Pre-warming:** The monthly billing job calls `UsageSummaryService.getMonthlySummary()` for every tenant. As a side effect, this populates the cache for the just-closed month. The first user query after billing finishes is a cache hit.

**Fail-open:** Cache read and write failures are caught, logged at warn level, and treated as a miss. The endpoint always falls back to computing from the database.


