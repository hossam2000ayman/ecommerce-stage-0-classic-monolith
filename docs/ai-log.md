# AI log: Stage 0

What the AI did, what was wrong, and how it was checked.

## 2026-12-26

**What the AI wrote:** the scaffold and, at my request, the Stage 0 code: schema, order flow, jobs worker and tests.

| What was wrong | How it was found | Fix |
|---|---|---|
| `docker-compose.yml` published Postgres on every network interface with the login `shop/shop` | Automated security review of the first commit | Port bound to `127.0.0.1` |
| The first check of the rollback test removed `@Transactional`. The tests failed, but only because the row lock needs a transaction, so it proved nothing about rollback | Reading the failure message, not just the red result | Kept the transaction and turned off rollback for declined payments instead |

**How the main claim was checked:** the concurrency test was also run with the row lock removed. It failed 10 times
out of 10: 10 or 11 of the 20 buyers got the same single item, even with `CHECK (quantity >= 0)` in place.

## 2026-12-30

**What the AI did:** ran the three experiments, and drafted the README architecture section and the Stage 0 column of the
comparison. I reviewed `placeOrder` and kept it as it is, with two known limits (see *Failure cases* in the README).

| What was wrong | How it was found | Fix |
|---|---|---|
| The first edit for the jobs experiment changed nothing, because the search pattern missed the tab indentation | Comparing the copy with the real code before running it | Corrected the edit, checked the difference again, then ran the test |
| The limit of 100 per product was checked per line, so listing the product twice got around it | Automated security review of the commit | The combined quantity is checked too, with a new test |

**How it was checked:** all 24 tests passed on the real code (25 after the quantity fix). Each experiment then failed the tests that cover the
protection it removed.
