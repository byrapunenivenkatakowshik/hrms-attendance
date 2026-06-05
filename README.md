# HRMS — Attendance & Overtime Settlement Engine

A Spring Boot backend I built for tracking daily attendance of construction site workers — clock-in/clock-out, automatic overtime calculation, and monthly payout settlement.

---

## What I Built

The core idea was simple: site supervisors need to clock workers in and out, and payroll needs accurate overtime numbers at month end. But the edge cases are what made it interesting — what if a worker forgets to clock out? What if settlement fails midway and the worker already got an SMS? What happens when Redis goes down at 2am on a construction site?

I tried to design around those real scenarios, not just the happy path.

---

## Tech Stack

- Java 17 + Spring Boot 3.2.5
- Hibernate / JPA (auto DDL, no manual migrations for now)
- Supabase as PostgreSQL (free tier)
- Redis for active worker cache
- Docker for running Redis locally

---

## Running It Locally

### Prerequisites
- Java 17 (I used Temurin)
- Maven 3.9+
- Docker Desktop

### 1. Supabase Setup

Create a free project at [supabase.com](https://supabase.com). Once it's ready:

Go to **Settings → Database → Connection string → Session mode**

Make sure you pick **port 6543** (the PgBouncer pooler), not 5432. I learned this the hard way — the direct connection hits Supabase's connection limit fast under any real load. The pooler handles it properly.

The JDBC URL will look like:
```
jdbc:postgresql://aws-0-ap-south-1.pooler.supabase.com:6543/postgres?user=postgres.YOURREF&password=YOURPASS
```

### 2. Redis

Start Docker Desktop, then from the project root:

```bash
docker-compose up -d
```

This spins up Redis on `localhost:6379`. That's it.

### 3. Start the App

```powershell
$env:DB_URL      = "jdbc:postgresql://YOUR_SUPABASE_POOLER_URL:6543/postgres?user=postgres.xxx&password=xxx"
$env:DB_USERNAME = "postgres.xxx"
$env:DB_PASSWORD = "yourpassword"

mvn spring-boot:run
```

Hibernate creates all four tables on first boot (`ddl-auto: update`). App runs on port 8080.

### 4. Seed Some Data

You need at least one site and one worker before the attendance APIs make sense:

```bash
curl -X POST http://localhost:8080/api/sites \
  -H "Content-Type: application/json" \
  -d '{"name": "Greenfield Phase 2", "location": "Hyderabad"}'

curl -X POST http://localhost:8080/api/workers \
  -H "Content-Type: application/json" \
  -d '{"name": "Ravi Kumar", "phone": "9876543210", "designation": "MASON", "dailyWageRate": 800}'
```

---

## APIs

### Attendance
```
POST /api/attendance/clock-in          { workerId, siteId }
POST /api/attendance/clock-out         { workerId }
GET  /api/attendance/active            — reads from Redis only, no DB
GET  /api/attendance/log?workerId=1&from=2026-06-01&to=2026-06-30&page=0&size=20
```

### Overtime
```
GET  /api/overtime/summary/{workerId}?month=2026-05
POST /api/overtime/settle/{workerId}?month=2026-05
```

### Workers & Sites
```
POST   /api/workers
GET    /api/workers / /api/workers/{id}
PUT    /api/workers/{id}      — also invalidates Redis cache
DELETE /api/workers/{id}      — soft deactivate

POST   /api/sites
GET    /api/sites / /api/sites/{id}
DELETE /api/sites/{id}
```

---

## Business Logic I Implemented

- Standard shift is 8 hours. Anything beyond is overtime.
- OT rate: 1.5x daily wage for the first 2 overtime hours, 2x after that.
- Monthly cap: 60 OT hours per worker. If a clock-out would push past that, I still record the attendance but cap the OT entry at whatever hours remain.
- If a shift goes beyond 16 hours, the attendance record is flagged for manual review.
- A worker can't clock in twice without clocking out first — returns a 409 with which site they're at.
- Settlement only works for past months. Current month is blocked. Once settled, entries are locked.

---

## Error Responses

Everything returns structured JSON, no stack traces leaking out:

```json
{
  "error": "DUPLICATE_CLOCK_IN",
  "message": "Worker is already clocked in at Site: Greenfield Phase 2",
  "timestamp": "2026-06-05T10:30:00Z"
}
```

---

## Why I Didn't Fork the Suggested Repo

I looked at the amigoscode repo. It's basically a starter template with an employee list, a React frontend, and no payroll logic at all. Forking it would've meant ripping out most of it and building the actual domain on top of a skeleton that wasn't designed for this.

I decided it made more sense to start clean so I could design the schema and service layers the way the problem actually required. The assignment said I could use a different repo if I preferred — this was my reasoning.

---

## AI Tools I Used

I used **Claude**, **ChatGPT**, and **Perplexity** throughout this assignment.

Perplexity helped me quickly look up the Supabase pooler vs direct connection difference and what HikariCP's `max-lifetime` should be set to relative to Supabase's idle timeout — I knew the concepts but wanted to verify the exact values before putting them in config.

ChatGPT helped me think through the SMS + transaction problem (LF-204). I described the bug scenario and asked what approaches exist — it confirmed `@TransactionalEventListener` with `AFTER_COMMIT` was the right pattern, which I then implemented.

Claude helped me generate boilerplate code once I'd worked out what each class needed to do — entities, DTOs, the repository queries. I wrote the business logic myself (the overtime calculation, the monthly cap, the settlement rules) and used Claude to turn it into clean Spring Boot code faster than I would have typing it all out.

I was able to explain every line of code and every decision when I reviewed it. That's the bar I held myself to.

---

## Design Decisions Worth Calling Out

**Schema**: I used `clock_out IS NULL` to mark an open attendance record instead of a status column. A status column can get out of sync; a null clock-out is a single source of truth that the DB constraint enforces.

**OvertimeEntry as a separate table**: I could've stored overtime hours directly on AttendanceLog, but payroll settlement is its own concern — you query it differently, it has its own status lifecycle, and keeping it separate meant settlement logic doesn't have to touch attendance records at all.

**Redis key per worker**: Each active worker gets their own key `active_worker:{workerId}` with a 16-hour TTL. The TTL isn't just a cleanup — it's a business rule. Nobody stays clocked in for 16 hours; if the key expires, something went wrong and the DB record is already flagged. The `active_workers_index` set lets me list all active workers without scanning keys.

**External API call outside @Transactional**: The overtime summary calls an external government API for min wage rates. I fetch that *before* the DB work starts so I'm not holding a HikariCP connection idle during a 3-5 second network call. With a pool of 10 connections and 20 concurrent requests, that math doesn't work.

**@Transactional only where it matters**: I annotated at the method level, not class level. `getOvertimeSummary` is deliberately not transactional — putting `@Transactional` on the class would silently wrap the external API call in a transaction and hold a DB connection the whole time.

---

## What I'd Do Differently With More Time

- Replace `@TransactionalEventListener` for SMS with an outbox table pattern — persist the notification intent in the same transaction, process it with a background job. Survives app restarts, retryable, auditable.
- Add Testcontainers for integration tests. Unit tests that mock the DB gave me false confidence on a previous project; real DB tests in CI catch things mocks don't.
- Pre-aggregate overtime summaries at clock-out time so the summary endpoint doesn't query across 60 rows per worker per month at read time.
