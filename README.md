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

| Method | Path | Description |
|---|---|---|
| `POST` | `/tenants` | Create a new tenant |
| `GET` | `/tenants/{id}` | Get tenant by ID |
| `PATCH` | `/tenants/{id}` | Update tenant name and/or plan |
| `GET` | `/tenants/{id}/plan` | Get the tenant's current plan details |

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
```

Migrations are managed by **Flyway** (`src/main/resources/db/migration`).
