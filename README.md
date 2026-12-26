# Stage 0: Classic monolith

**Dates:** Sun Dec 27 – Wed Dec 30, 2026

## Goal
One Spring Boot app, one PostgreSQL database, classic layers (controller → service → repository →
domain). Learn what one database transaction gives you for free, before splitting anything.

## What to build
- Spring Boot 4.2.1 app on Java 21 (Gradle Kotlin DSL): Web MVC, Data JPA, Validation, PostgreSQL 18,
  Flyway, Testcontainers. (Planned as Boot 3; switched because Initializr now offers only Boot 4.x.)
- Packages: `controller`, `service`, `repository`, `domain`.
- Tables: `products`, `inventory`, `orders`, `order_items`, `payments`, `jobs`.
- `POST /orders`: check stock, reserve it, take payment, confirm the order.
- A `@Scheduled` worker that picks jobs from the `jobs` table.
- `docker-compose.yml` for local PostgreSQL.

## The four shared problems
| Problem | How Stage 0 solves it |
|---|---|
| **Last item in stock** | Lock the inventory row: `SELECT ... FOR UPDATE` (pessimistic), or a `@Version` column that makes the second writer fail (optimistic). |
| **Payment fails** | Order, stock change and payment are in one `@Transactional` method. An exception rolls all of it back. |
| **Slow work** | Insert a row into `jobs` in the same transaction; a `@Scheduled` worker picks pending rows (`FOR UPDATE SKIP LOCKED`) and runs them. |
| **Server down** | Everything that was committed is in Postgres; whatever was not committed never happened. Jobs left mid-run need a retry rule (status + attempts + `locked_at`). |

## Done-when test
**Two parallel buyers never get the last item twice.** An integration test (Testcontainers Postgres)
seeds stock = 1, fires N concurrent `placeOrder` calls, and asserts: exactly one order is confirmed,
the rest are rejected, and stock ends at 0, never below.

## What to read
- PostgreSQL docs: *Explicit Locking*, section on row-level locks (`FOR UPDATE`, `SKIP LOCKED`).
- PostgreSQL docs: *Transaction Isolation*, with the Read Committed behaviour.
- Spring Data JPA reference: `@Lock` and `@Version` (optimistic locking).
- Spring Framework reference: *Declarative transaction management* (`@Transactional`, rollback rules,
  why self-invocation skips the proxy).
- Flyway docs: *Migrations* (naming `V1__init.sql`).

## Architecture
<!-- Fill this in yourself on Wed Dec 30. -->

### Tiers

### Boundaries

### Data model

### Failure cases

### One trade-off, and what it gave up
