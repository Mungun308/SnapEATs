# ADR-0002: Private Order Schema, Optimistic Locking

## Status
Accepted (2026-12-20)

## Context
Three actors write to the same order within seconds: the customer (cancel), several station cooks (bump lines in
parallel on different tablets) and the courier (pickup). In the prototype:

- The reporting team read and *wrote* the shared `orders` table directly, so a column rename broke their jobs and
  their ad-hoc updates bypassed the food-waste rule (orders cancelled after cooking).
- Two cooks bumping the last two lines simultaneously produced a lost update: both read "1 line open", both
  wrote, the order never reached READY_FOR_PICKUP and the courier was never dispatched.
- The aggregate and the table had the same shape, so persistence concerns leaked into the model.

## Decision
1. **Database-per-bounded-context:** the Kitchen Order Routing context owns a private schema
   `kitchen_core_db` (`food_orders`, `order_lines`). No other context gets credentials; they consume domain events
   or call the REST API. In Docker Compose the database has no published port.
2. **Aggregate = consistency boundary = one transaction:** `FoodOrder` with its `OrderLine`s is loaded and saved
   as a unit (`@ElementCollection`, eager), one aggregate per `@Transactional` use case.
3. **Separate persistence model:** `FoodOrderJpaEntity` + `OrderLineEmbeddable` live in
   `infrastructure.persistence`; `FoodOrderPersistenceMapper` converts both ways; `FoodOrder.rehydrate(...)`
   reconstitutes without re-running creation invariants or emitting events.
4. **Optimistic locking:** `@Version Long version` on the entity. A concurrent update fails with
   `ObjectOptimisticLockingFailureException`, mapped to **HTTP 409 "Concurrent modification"**; the tablet reloads
   and retries.
5. H2 for dev/test, PostgreSQL 16 in containers (Spring profile `postgres`).

## Consequences

### Positive Consequences
- Lost updates on bumps are impossible; the conflict is visible and recoverable.
- The schema can evolve (indexes, column splits) without touching domain code.
- Other teams are decoupled from table structure; reporting moves to events.

### Operational Costs Accepted
1. **Retry burden on clients and 409 noise during peaks:** at lunch rush, cooks on the same order collide; each
   collision costs an extra round trip and a reload of the whole aggregate. Kitchen tablets must implement
   retry-on-409, and dashboards show 409s that are not bugs.
2. **Whole-aggregate writes:** `@ElementCollection` rewrites all line rows on every save (delete + insert). For a
   20-line order a single bump writes ~21 rows — more I/O and WAL volume than a targeted `UPDATE`.
3. **No cross-context SQL joins:** reports such as "average prep time per courier" need data from Dispatch and
   Routing; they now require event-fed read models or API composition, i.e. extra infrastructure and eventual
   consistency (minutes of lag in reports).

## Rejected Alternatives
- **Shared database for all contexts with pessimistic `SELECT … FOR UPDATE`:** simple joins and no 409s, but
  row locks held across the payment call would serialize the kitchen and risk deadlocks; shared tables recreate
  the coupling that broke reporting. Rejected.
- **Event Sourcing for orders:** perfect audit trail and natural fit for events, but requires an event store,
  snapshotting and projection rebuilding — too much operational complexity for the team and timeline.
