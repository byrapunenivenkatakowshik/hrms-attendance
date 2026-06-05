# HRMS Attendance & Overtime Settlement Engine

Java Spring Boot backend for tracking daily attendance of construction site workers,
calculating overtime, and settling monthly payouts.

---

## Stack

- **Java 17** + **Spring Boot 3.2.5**
- **Hibernate / JPA** — ORM, schema auto-created on first run
- **Supabase** — PostgreSQL database (free tier)
- **Redis** — active worker cache with 16-hour TTL
- **Docker** — for running Redis locally

---

## Setup

### 1. Prerequisites

| Tool | Version |
|------|---------|
| Java | 17 (Temurin) |
| Maven | 3.9+ |
| Docker Desktop | Any recent |

### 2. Supabase Database

1. Create a free project at [supabase.com](https://supabase.com)
2. Go to **Settings → Database → Connection string**
3. Select **Session mode** tab (port **6543** — PgBouncer pooler, NOT port 5432)
4. Copy the URI. It looks like:
   ```
   postgresql://postgres.abcxyz:YOUR_PASSWORD@aws-0-ap-south-1.pooler.supabase.com:6543/postgres
   ```
5. Convert to JDBC format:
   ```
   jdbc:postgresql://aws-0-ap-south-1.pooler.supabase.com:6543/postgres?user=postgres.abcxyz&password=YOUR_PASSWORD
   ```

> **Why port 6543?** The direct connection (5432) has a hard limit of ~60 connections on Supabase free tier.
> PgBouncer at 6543 multiplexes connections, making the pool behave correctly under load.

### 3. Redis (Docker)

Start Docker Desktop, then run:

```bash
docker-compose up -d
```

Redis will run on `localhost:6379`. To stop: `docker-compose down`.

### 4. Run the app

```powershell
# Set your Supabase credentials
$env:DB_URL      = "jdbc:postgresql://aws-0-ap-south-1.pooler.supabase.com:6543/postgres?user=postgres.abcxyz&password=YOUR_PASSWORD"
$env:DB_USERNAME = "postgres.abcxyz"
$env:DB_PASSWORD = "YOUR_PASSWORD"

# Run (Hibernate will auto-create all tables on first boot)
mvn spring-boot:run
```

The app starts on **http://localhost:8080**. Tables are created automatically by Hibernate (`ddl-auto: update`).

### 5. Seed test data (optional)

Create a worker and site first before testing attendance APIs:

```bash
# Create a site
curl -X POST http://localhost:8080/api/sites \
  -H "Content-Type: application/json" \
  -d '{"name":"Greenfield Phase 2","location":"Hyderabad"}'

# Create a worker
curl -X POST http://localhost:8080/api/workers \
  -H "Content-Type: application/json" \
  -d '{"name":"Ravi Kumar","phone":"9876543210","designation":"MASON","dailyWageRate":800}'
```

---

## API Reference

### Attendance

| Method | Endpoint | Description |
|--------|----------|-------------|
| POST | `/api/attendance/clock-in` | Clock a worker in at a site |
| POST | `/api/attendance/clock-out` | Clock a worker out, calculates OT |
| GET | `/api/attendance/active` | All currently clocked-in workers (Redis only) |
| GET | `/api/attendance/log?workerId=1&from=2026-06-01&to=2026-06-30&page=0&size=20` | Paginated attendance history |

### Overtime

| Method | Endpoint | Description |
|--------|----------|-------------|
| GET | `/api/overtime/summary/{workerId}?month=2026-05` | Monthly OT summary with breakdown |
| POST | `/api/overtime/settle/{workerId}?month=2026-05` | Settle all pending OT for a past month |

### Workers & Sites

| Method | Endpoint | Description |
|--------|----------|-------------|
| POST | `/api/workers` | Create worker |
| GET | `/api/workers/{id}` | Get worker |
| PUT | `/api/workers/{id}` | Update worker (invalidates Redis cache) |
| DELETE | `/api/workers/{id}` | Deactivate worker |
| POST | `/api/sites` | Create site |
| GET | `/api/sites` | List all sites |
| DELETE | `/api/sites/{id}` | Deactivate site |

---

## Business Rules

- **Standard shift**: 8 hours. Hours beyond 8 = overtime.
- **OT rate**: 1.5× daily wage for first 2 OT hours, 2× beyond that.
- **Monthly cap**: 60 OT hours per worker. Clock-out still records, but OT entry is capped.
- **16-hour flag**: Shifts longer than 16 hours are flagged for review.
- **No double clock-in**: Worker must clock out before clocking in again.
- **Settlement**: Only past months can be settled. Current month is blocked.
- **Atomic settlement**: All entries for a worker+month settle together or none do.

---

## Error Response Format

All validation and business rule failures return structured JSON:

```json
{
  "error": "DUPLICATE_CLOCK_IN",
  "message": "Worker is already clocked in at Site: Greenfield Phase 2",
  "timestamp": "2026-06-05T10:30:00Z"
}
```

---

## Which HRMS was forked

This project was built from scratch rather than forking an existing repo.
The suggested amigoscode repo is a React + Spring Boot full-stack template with a basic
employee list — it has no attendance, no overtime, no Redis, and no multi-profile config.
Starting from scratch gave full control over schema design and avoided fighting
around an existing structure that doesn't match the domain.

---

## AI Tools Used

- **Claude (Anthropic)** — primary tool for code generation across all files:
  entities, services, controllers, Redis caching layer, ticket fixes, application.yml tuning.
  Used interactively throughout the session.

All generated code was reviewed, and the architecture decisions (schema design,
overtime math, transaction boundaries, Redis key strategy) were reasoned through
before asking Claude to implement them.

---

## Design Decisions

### Schema

- `AttendanceLog` uses `clock_out IS NULL` as the indicator that a worker is currently active.
  This avoids a separate `status` column that could get out of sync.
- `OvertimeEntry` is a separate table from `AttendanceLog` to keep payroll concerns separate
  from time-tracking concerns. Settlement can be queried and audited independently.
- All monetary values use `BigDecimal` with `precision=10, scale=2` — never `double` for money.
- Indexes on `worker_id + clock_in` and `worker_id + settlement_status` cover the two most
  common query patterns.

### Redis Strategy

- Active workers stored as individual string keys `active_worker:{workerId}` with 16h TTL.
  The TTL is a safety net: if clock-out is missed (phone dies, supervisor forgets), the cache
  entry expires automatically and the DB record is flagged.
- A Redis Set `active_workers_index` tracks all active IDs so GET /active doesn't need SCAN.
  Stale entries (expired key, index entry still present) are cleaned up lazily on the next read.
- Cache invalidated on worker profile update so stale name/designation/wage is never served.

### Transactions

- `AttendanceService.clockOut` and `OvertimeService.settle` are `@Transactional` at method level.
  The class is NOT annotated at class level — this is intentional. `OvertimeService.getOvertimeSummary`
  is not transactional because it must call `minWageApiClient.fetch()` before opening a DB connection.
  If the class were `@Transactional`, every public method would hold a connection during the external call.

### Things I'd do differently with more time

1. **Outbox pattern for SMS**: instead of `@TransactionalEventListener`, persist a `notification_outbox`
   row in the same transaction, then a background job processes and sends. Survives app restarts.
2. **Separate read model**: overtime summary queries aggregate across many rows. A pre-computed
   monthly summary table updated on clock-out would make the summary endpoint O(1).
3. **Redis Streams for missed clock-outs**: when a 16h TTL fires, push a message to a stream
   so supervisors are notified rather than just flagging the DB record.
4. **Integration tests with Testcontainers**: spin up real Postgres and Redis in tests instead
   of mocking. The assignment brief mentioned getting burned by mock/prod divergence.
