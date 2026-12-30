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

## How to run
Needs Docker and Java 21.

```bash
./gradlew test            # starts its own Postgres
docker compose up -d      # local Postgres
./gradlew bootRun         # http://localhost:8080
```

There is no product API yet, so add one by hand and then buy it:

```bash
docker compose exec postgres psql -U shop -d shop -c "WITH p AS (INSERT INTO products (name, price) VALUES ('Lamp', 25) RETURNING id) INSERT INTO inventory (product_id, quantity) SELECT id, 1 FROM p RETURNING product_id"

curl -i localhost:8080/orders -H "Content-Type: application/json" -d '{"customerEmail":"buyer@example.com","paymentToken":"tok_ok","items":[{"productId":1,"quantity":1}]}'
```

Use the returned `product_id` in the request (Git Bash syntax). The payment provider and the email sender are
fakes: the token `tok_declined` is refused, any other is accepted.

| Result | Status |
|---|---|
| Order confirmed | 201 |
| Invalid request | 400 |
| Payment declined | 402 |
| Unknown product | 404 |
| Not enough stock | 409 |

## How I used AI
See [docs/ai-log.md](docs/ai-log.md).

## Architecture

### Tiers
```
HTTP -> controller -> service -> repository -> PostgreSQL
                         |
                         +-> PaymentGateway (fake)

JobWorker (@Scheduled) -> jobs table -> ConfirmationSender (fake)
```
- **controller:** checks the request and turns exceptions into status codes. No business rules.
- **service:** `OrderService.placeOrder` runs the checkout and owns the transaction. `JobWorker` runs slow work later.
- **repository:** database access. JPA for the shop tables, plain SQL for `jobs` because it needs `SKIP LOCKED`.
- **domain:** the entities and their rules, such as "you can't reserve more than is left" (`Inventory.reserve`).

### Boundaries
- One app, one database, one transaction per checkout. That transaction is the strongest boundary here.
- Payment and email sit behind interfaces, so a real provider can replace the fakes.
- Catalog, Inventory, Orders and Payments are only packages by layer. Nothing stops one from using another's
  tables. Stage 1 fixes that.

### Data model
| Table | Why it looks like this |
|---|---|
| `products` | Changes rarely |
| `inventory` | Separate from `products`, so a buyer locks the stock without locking the product |
| `orders`, `order_items` | `unit_price` is a copy, so a later price change doesn't rewrite old orders |
| `payments` | `UNIQUE (order_id)`: one payment per order |
| `jobs` | Slow work, saved in the same transaction as the order |

### Failure cases
| What goes wrong | What happens |
|---|---|
| Two buyers want the last item | The second waits on the row lock, then sees 0 left and gets a 409 |
| Payment is declined | The exception rolls back the order and the stock. The buyer gets a 402 |
| Sending the confirmation fails | The order stays. The job is retried 30 seconds later, up to 5 attempts |
| App dies before the commit | Postgres rolls back. No order, and the stock is unchanged |
| App dies while running a job | After 5 minutes another run picks the job up. The email could be sent twice |
| App dies after a real charge, before the commit | **Not solved:** the customer is charged and has no order |
| Buyer sends the same request twice | **Not solved:** two orders. It needs an idempotency key |

### One trade-off, and what it gave up
I lock the stock row (`SELECT ... FOR UPDATE`) and keep it locked during the payment call. This keeps checkout simple:
one transaction, and nothing to undo by hand. The cost is waiting: buyers of the same product go one at a time, so
if payment takes 2 seconds, that product sells at most about one order every 2 seconds. Buyers of other products
aren't blocked by that lock. The usual fix is to reserve stock in one short transaction, charge outside it, then
confirm or release, which means handling the failures myself.

## Experiments: what each protection is worth
Run on 2026-12-30. Each one removes a single protection in a throwaway copy, then runs the tests that cover it.

| Removed | What happened |
|---|---|
| The row lock (`@Lock`) | With 1 item and 20 buyers, 8 to 10 buyers got it, in 10 runs out of 10. With 20 two-product carts, all 20 orders went through but the stock of the first product only dropped by 4 |
| The rollback for declined payments (`noRollbackFor`) | Payment was refused, but the stock still dropped from 5 to 3 |
| `SKIP LOCKED` in the job query | The second worker waited for the first one's row until its 5 second timeout, instead of taking the next job |

`CHECK (quantity >= 0)` doesn't save us without the lock. Every buyer reads 1 and writes 0, so the stock never goes
below zero while the same item is sold again and again.
