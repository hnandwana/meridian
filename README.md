# Meridian

A multi-tenant **Usage Tracking & Billing Engine** built with Spring Boot, PostgreSQL, and Redis.

---

## What It Does

Meridian is the backend subsystem responsible for:
- Managing **tenants** and their **subscription plans**
- Tracking **API usage events** per tenant
- Enforcing **rate limits** based on plan tier (requests/minute, requests/day)
- Supporting **monthly billing** based on included quota and overage rates

---

## How the System Works

Meridian is **not** the API that tenants call directly. It is a metering layer that sits alongside the real platform — like Stripe sits alongside a product to handle billing.

```
Tenant → API Gateway → [consults Meridian] → Real Platform
                              ↑
                        records events,
                        checks rate limits,
                        calculates billing
```

The API Gateway is the chokepoint. Meridian tells the gateway whether to allow or block a request. The gateway acts on that decision.

### Two Types of Limits

Meridian enforces two fundamentally different kinds of limits:

**1. Hard limits — per-minute and per-day (Redis)**

These are enforced in real time. When a tenant crosses their per-minute or per-day limit, Meridian returns HTTP 429. The gateway sees this and blocks the request — it never reaches the real platform.

```
Request 1–20  → within limit  → accepted=true  → platform serves the request
Request 21    → limit exceeded → accepted=false → gateway returns 429 to tenant
```

Redis is used here because it handles thousands of concurrent increments atomically. A simple database row would have race conditions under load.

**2. Soft limit — monthly quota (billing)**

The monthly quota is never enforced in real time. Requests keep going through even after the included quota is used up. At billing time, the overage is calculated:

```
Tenant on STARTER: 30,000 accepted requests in August
Included in plan:  25,000
Overage:            5,000 × $0.002 = $10.00 charge
```

This is why the overage rate exists. If monthly were a hard limit, there would be no need to store `overage_rate_usd` at all.

### What "accepted" Means

Every usage event is stored in the database with an `accepted` flag:
- `accepted=true` — the request was within the per-minute and per-day limits
- `accepted=false` — the request was rate-limited (still recorded for audit, not billed)

Overage billing is calculated on `accepted` requests only. Blocked requests never reached the platform, so they are never billed.

### Rate Limiter Design

Redis fixed-window algorithm — two counters per tenant:
- `rl:{tenantId}:m:{epochMinute}` — resets every minute
- `rl:{tenantId}:d:{epochDay}` — resets every day

Each counter is incremented atomically via Redis `INCR`. TTL is set on the first hit. If Redis is unreachable, Meridian fails open (all requests allowed, outage is logged).

### Summary Cache

Monthly summaries are expensive to compute (aggregation over potentially millions of rows). Results are cached in Redis:
- **Past months** — 1-day TTL. The data is final and never changes, but recomputing the summary is cheap (six indexed queries), so a long TTL adds little value beyond absorbing burst traffic right after the billing job pre-warms the cache.
- **Current month** — 60-second TTL. Data is still arriving; up to 60s of staleness is acceptable.

---

## Tech Stack

| Layer | Technology |
|---|---|
| Language | Java 21 |
| Framework | Spring Boot 3.5 |
| Database | PostgreSQL 16 |
| Cache / Rate Limiting | Redis 7 |
| Schema Migrations | Flyway |
| API Docs | SpringDoc OpenAPI (Swagger UI) |
| Testing | JUnit 5, Mockito, Testcontainers |
| Build | Maven |
| Container | Docker (multi-stage build) |

---

## Project Structure

```
src/main/java/io/superfans/meridian/
├── common/
│   ├── config/          # OpenAPI configuration
│   └── exception/       # Global exception handler + custom exceptions
├── plan/                # Plan entity, repository, DTOs
├── tenant/              # Tenant controller, service, entity, repository, DTOs
├── usage/
│   ├── ratelimit/       # RateLimiter interface + Redis implementation
│   ├── summary/         # Monthly summary service, repository, cache
│   └── dto/             # Request/response DTOs
└── validation/          # Custom @ValidPlan constraint
```

---

## Plans

Three subscription tiers are seeded at startup:

| Plan | Req/min | Req/day | Monthly included | Overage rate |
|---|---|---|---|---|
| `STARTER` | 20 | 1,000 | 25,000 | $0.002 |
| `GROWTH` | 100 | 10,000 | 200,000 | $0.001 |
| `ENTERPRISE` | 500 | 100,000 | 1,000,000 | $0.0005 |

---

## API Endpoints

Base path: `/api/v1`

**Tenant Management**

| Method | Path | Description |
|---|---|---|
| `POST` | `/tenants` | Create a new tenant |
| `GET` | `/tenants/{id}` | Get tenant by ID |
| `PATCH` | `/tenants/{id}` | Update tenant name and/or plan |
| `GET` | `/tenants/{id}/plan` | Get the tenant's current plan details |

**Usage**

| Method | Path | Description |
|---|---|---|
| `POST` | `/tenants/{id}/usage` | Record a usage event, returns rate limit status |
| `GET` | `/tenants/{id}/usage?from=2025-08-01&to=2025-08-31` | List usage events (paginated) |
| `GET` | `/tenants/{id}/usage/summary?month=2025-08` | Monthly aggregated summary (cached) |

Interactive docs available at **`/swagger-ui.html`** when the app is running.

### Example — Create Tenant

```http
POST /api/v1/tenants
Content-Type: application/json

{
  "name": "Acme Corp",
  "plan": "GROWTH"
}
```

```json
{
  "id": "550e8400-e29b-41d4-a716-446655440000",
  "name": "Acme Corp",
  "plan": "GROWTH",
  "createdAt": "2026-04-26T10:00:00Z",
  "updatedAt": "2026-04-26T10:00:00Z"
}
```

### Error Response Shape

All errors follow a consistent structure:

```json
{
  "code": "not_found",
  "message": "Tenant not found: 550e8400-e29b-41d4-a716-446655440000"
}
```

---

## Running Locally

### Prerequisites
- Java 21
- Docker (for PostgreSQL + Redis)

### Start dependencies

```bash
docker run -d --name meridian-postgres \
  -e POSTGRES_DB=meridian \
  -e POSTGRES_USER=meridian \
  -e POSTGRES_PASSWORD=<your-password> \
  -p 5432:5432 postgres:16-alpine

docker run -d --name meridian-redis \
  -p 6379:6379 redis:7-alpine
```

### Run the app

```bash
./mvnw spring-boot:run
```

The app starts on **`http://localhost:8080`**.

Flyway runs automatically on startup and applies all migrations.

### Configuration

All settings can be overridden via environment variables:

| Variable | Default | Description |
|---|---|---|
| `DB_URL` | `jdbc:postgresql://localhost:5432/meridian` | JDBC URL |
| `DB_USERNAME` | `meridian` | DB username |
| `DB_PASSWORD` | *(required)* | DB password |
| `REDIS_HOST` | `localhost` | Redis host |
| `REDIS_PORT` | `6379` | Redis port |

---

## Running with Docker

```bash
docker build -t meridian .
docker run -p 8080:8080 \
  -e DB_URL=jdbc:postgresql://host.docker.internal:5432/meridian \
  -e DB_USERNAME=meridian \
  -e DB_PASSWORD=<your-password> \
  -e REDIS_HOST=host.docker.internal \
  meridian
```

---

## Running Tests

```bash
./mvnw test
```

Integration tests spin up real **PostgreSQL** and **Redis** containers automatically via Testcontainers. Docker must be running.

- **Unit tests** — `TenantServiceTest` covers all service logic with Mockito mocks
- **Integration tests** — `TenantControllerIT` hits real HTTP endpoints against a real database
- **Smoke test** — `MeridianApplicationTests` verifies the full Spring context loads

---

## Database Schema

```
plans
 └── id, code, requests_per_minute, requests_per_day,
     included_monthly_requests, overage_rate_usd

tenants
 └── id, name, plan_id (FK → plans), created_at, updated_at

usage_events
 └── id, tenant_id (FK → tenants), endpoint, method,
     response_status, response_time_ms, bytes_transferred,
     called_at, recorded_at, accepted
```

Index on `(tenant_id, called_at DESC)` on `usage_events` — serves the list and summary queries directly.

Migrations are managed by **Flyway** (`src/main/resources/db/migration`).
