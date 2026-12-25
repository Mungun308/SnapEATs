# ADR-0001: Hexagonal Modular Monolith

## Status
Accepted (2026-12-20)

## Context
The kitchen rules change often: restaurants ask for new routing rules (e.g. "send noodles to the grill when the
wok queue is longer than 5"), new cancellation rules, new delivery-fee thresholds. In the naive prototype these
rules lived in a 900-line `OrderController` that called `JdbcTemplate`, the payment SDK and logging directly:

- A routing change required editing the controller and re-running slow `@SpringBootTest`s (~8 s each), so
  developers stopped writing tests for rules.
- The JPA entity *was* the business object; a schema change (adding `line_position`) broke routing code.
- The payment SDK's response codes (`"00"`, `"51"`) leaked into business `if` statements.

Constraints: one developer, a 10-week build window, Java 21 / Spring Boot 3 mandated, must be demonstrable on a
laptop, team has no Kubernetes or message-broker operations experience.

## Decision
Adopt **Hexagonal Architecture (Ports & Adapters)** inside a **single deployable Spring Boot service** (modular
monolith) with three packages:

- `domain` — pure Java 21: `FoodOrder` aggregate, `OrderLine`, records as Value Objects, `OrderStatus` State
  machine, `KitchenRoutingStrategy`, domain events, and the outbound **ports** (`FoodOrderRepositoryPort`,
  `PaymentPort`, `MenuCatalogPort`, `DomainEventPublisherPort`).
- `application` — `FoodOrderApplicationService`: transactions and orchestration only, no rules.
- `infrastructure` — driving adapters (REST controllers) and driven adapters (JPA, payment ACL, Spring events,
  in-memory catalog, metrics decorator).

The dependency rule (outer → inner only) is an executable fitness function: `ArchitectureFitnessTest`
(`domain_must_not_depend_on_frameworks`, `hexagonal_onion_layers_are_respected`,
`adapters_must_not_know_each_other`) runs in its own CI stage and blocks the merge request.

## Consequences

### Positive Consequences
- 29 domain tests run in < 0.1 s without a Spring context; new routing rules are test-first.
- Swapping H2 → PostgreSQL, or Spring events → Kafka, touches one adapter class each.
- Supporting contexts (Catalog, Dispatch) already sit behind ports/events, so extracting them into services later
  is a deployment change, not a redesign.

### Operational Costs Accepted
1. **Mapping code volume and allocation overhead:** every request maps JSON DTO → command → aggregate →
   JPA entity and back (`FoodOrderPersistenceMapper`, `OrderViewMapper`, ~250 extra lines). Each save allocates
   a fresh entity graph and Hibernate `merge()` copies it, adding measurable GC pressure under the lunch rush.
2. **Deeper call stacks and indirection for debugging:** a request crosses controller → service → aggregate →
   strategy decorator → port → adapter → Spring Data proxy → Resilience4j AOP proxy. Stack traces are long and
   new developers need the C4 L3 diagram to find where a rule lives.
3. **Single deployable = shared fate:** a memory leak in an event listener or a bad release takes down order
   intake, kitchen bumping and the menu together; all modules scale together even though only `POST /orders`
   is hot at noon.

## Rejected Alternatives
- **Classical 3-tier layered architecture with JPA entities as the domain model:** fastest to start, but it is
  exactly the prototype's failure mode — business invariants end up in services and entities with public setters,
  and `jakarta.persistence` annotations couple rules to the schema. Rejected because modifiability is quality goal 3.
- **Microservices per bounded context (Ordering, Kitchen, Dispatch, Payment) from day one:** clean autonomy but
  requires a broker, distributed tracing, sagas for cancel/refund and 4 pipelines. With one developer and no ops
  experience, the operational cost outweighs the benefit at current load (≈ 50 orders/s peak). The modular
  monolith keeps this door open.
