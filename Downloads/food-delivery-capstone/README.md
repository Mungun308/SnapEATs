# Food Delivery & Kitchen Routing — Architectural Capstone

> **Student Name:** [Your Full Name]
> **Student ID:** [Your Student ID]
> **Assigned Domain ID & Name:** [ID] - Food Delivery & Kitchen Routing
> **Branch:** `spike/food-delivery-kitchen-routing`
> **Course:** ICSI304 Software Architecture and Design, Winter 2026/2027

---

## 1. Problem Statement & "Before" Anti-Pattern

A cloud kitchen receives food orders from a mobile app. Each order mixes items that are cooked on different
stations (burger → grill, khuushuur → fryer, tsuivan → wok, milk tea → beverage). The kitchen must split every
order into station tickets, keep queues balanced, know exactly when the *whole* order is ready, and call a courier
at that moment.

The naive prototype was a **"Big Ball of Mud" controller**:

- `OrderController` (900 lines) validated JSON, computed prices, chose stations with a hard-coded `switch`, called
  the payment SDK and wrote SQL — business rules were untestable without starting Spring and a database.
- The JPA entity was the business object with public setters; nothing prevented an order from being cancelled after
  the food was cooked (food waste) or from being marked ready while lines were still open.
- Station choice was static: at lunch rush the grill had 15 tickets while the wok idled.
- **Synchronous payment call without protection:** when the payment gateway slowed to 10 s, all 200 Tomcat
  threads blocked and *every* endpoint failed — cooks could not even bump tickets of already-paid orders.
- Two cooks bumping the last two lines at the same time caused a lost update, so the order never became ready and
  no courier came.

## 2. The "After" Architectural Solution

| Pillar | What was built | Where |
|---|---|---|
| **1. DDD** | Core context *Kitchen Order Routing*; supporting *Menu Catalog*, *Courier Dispatch*; generic *Payment*, *Notification*. Aggregate root `FoodOrder` enforcing 5 invariants, entity `OrderLine`, Value Objects as Java 21 records, sealed domain events | `docs/contexts.md`, `domain/` |
| **2. C4 & arc42** | C4 L1/L2/L3 in Mermaid; arc42 sections 1, 3, 4, 5, 6, 7, 8 | `docs/c4/`, `docs/arc42/` |
| **3. GoF patterns** | Creational: **Builder** (`FoodOrder.Builder`), **Factory** (`KitchenRoutingStrategyFactory`) · Structural: **Adapter** (`ResilientPaymentGatewayAdapter`, `JpaFoodOrderRepositoryAdapter`), **Decorator** (`MeteredRoutingStrategyDecorator`) · Behavioral: **Strategy** (`KitchenRoutingStrategy`), **State** (`OrderStatus`) | see table below |
| **4. REST & OpenAPI** | Hexagonal style, 8 endpoints, status codes 201/200/204/400/404/409 (+402/429), RFC 9457 ProblemDetail, springdoc `/swagger-ui.html`, async event side-channel after commit | `infrastructure/presentation`, `docs/openapi/contract.json` |
| **5. Quality & resilience** | ISO 25010 fault-tolerance scenario + utility tree; Resilience4j **Circuit Breaker** (payment) and **Rate Limiter** (order intake); 3 Nygard ADRs with ≥ 2 operational costs and rejected alternatives | `docs/quality-scenario.md`, `docs/adr/` |
| **6. Security & DevOps** | STRIDE threat model; multi-stage non-root Dockerfile; docker-compose with private PostgreSQL; `.gitlab-ci.yml` with separate ArchUnit stage; 53 automated tests | `docs/security-threat-model.md`, `Dockerfile`, `.gitlab-ci.yml` |

### GoF pattern map

| Pattern | Class | Why here |
|---|---|---|
| Builder | `domain/model/FoodOrder.java` (`FoodOrder.Builder`) | Order built line by line; invariants checked once in `build()` |
| Factory | `domain/routing/KitchenRoutingStrategyFactory.java` | `kitchen.routing.policy=LOAD_BALANCED` → concrete strategy |
| Adapter | `infrastructure/payment/ResilientPaymentGatewayAdapter.java` | Vendor API (`charge(...)`, code `"00"`) → `PaymentPort.authorize(...)` (also the ACL) |
| Decorator | `infrastructure/routing/MeteredRoutingStrategyDecorator.java` | Adds Micrometer metrics to any strategy |
| Strategy | `domain/routing/{CategoryBased,LoadBalanced}RoutingStrategy.java` | Swappable station selection |
| State | `domain/model/OrderStatus.java` | Each state owns its legal transitions |

### Order lifecycle

```mermaid
stateDiagram-v2
    [*] --> PLACED: Builder.build()
    PLACED --> IN_KITCHEN: recordPayment + routeToKitchen
    IN_KITCHEN --> READY_FOR_PICKUP: last line prepared
    READY_FOR_PICKUP --> PICKED_UP: handOverToCourier
    PICKED_UP --> DELIVERED: confirmDelivery
    PLACED --> CANCELLED: cancel
    IN_KITCHEN --> CANCELLED: cancel (no line prepared yet)
    DELIVERED --> [*]
    CANCELLED --> [*]
```

## 3. How to Run & Verify

Requirements: JDK 21 (Maven is downloaded by the wrapper), optionally Docker.

```bash
# 1. Compile and run all tests (domain unit, MockMvc contract, Resilience4j, ArchUnit)
./mvnw clean verify

# 2. Run locally (H2 in-memory)
./mvnw spring-boot:run

# 3. OpenAPI / Swagger UI
open http://localhost:8080/swagger-ui.html      # contract also in docs/openapi/contract.json

# 4. Docker: app + PostgreSQL
docker compose up --build
```

### Demo script (curl)

```bash
# menu
curl -s localhost:8080/api/v1/menu

# place an order -> 201 + Location; two skewers are spread over GRILL and WOK by LOAD_BALANCED routing
curl -i -X POST localhost:8080/api/v1/orders -H 'Content-Type: application/json' -d '{
  "customerId": "cust-1001",
  "deliveryAddress": {"street": "Peace Avenue 17", "district": "Sukhbaatar", "latitude": 47.9185, "longitude": 106.9176},
  "lines": [{"sku": "GRL-010", "quantity": 1}, {"sku": "GRL-010", "quantity": 1}, {"sku": "DRK-060", "quantity": 2}]
}'

# bump each line (use lineId values from the response); the last one -> READY_FOR_PICKUP + async courier dispatch
curl -X POST localhost:8080/api/v1/orders/{orderId}/lines/{lineId}/prepared

# courier
curl -X POST localhost:8080/api/v1/orders/{orderId}/pickup -H 'Content-Type: application/json' -d '{"courierId":"courier-77"}'
curl -X POST localhost:8080/api/v1/orders/{orderId}/delivery

# kitchen load & metrics
curl -s localhost:8080/api/v1/kitchen/stations/load
curl -s localhost:8080/actuator/metrics/kitchen.routing.decisions
```

**Circuit-breaker demo:** start with
`./mvnw spring-boot:run -Dspring-boot.run.arguments=--payment.gateway.simulated-failure-rate=1.0`, place 6 orders,
then `curl localhost:8080/actuator/circuitbreakers` shows `OPEN` and new orders return
`"paymentStatus": "DEFERRED_PENDING"` with 201.

### API summary

| Method | Path | Success | Errors |
|---|---|---|---|
| POST | `/api/v1/orders` | 201 + Location | 400, 429 |
| GET | `/api/v1/orders/{id}` | 200 | 404 |
| POST | `/api/v1/orders/{id}/lines/{lineId}/prepared` | 200 | 404, 409 |
| POST | `/api/v1/orders/{id}/pickup` | 200 | 400, 404, 409 |
| POST | `/api/v1/orders/{id}/delivery` | 200 | 404, 409 |
| DELETE | `/api/v1/orders/{id}` | 204 | 404, 409 |
| GET | `/api/v1/kitchen/stations/load` | 200 | — |
| GET | `/api/v1/menu` | 200 | — |

## 4. Architectural Artifacts Index
- **Strategic Bounded Contexts & Glossary:** [`docs/contexts.md`](docs/contexts.md)
- **C4 diagrams (Mermaid):** [`docs/c4/l1-context.mmd`](docs/c4/l1-context.mmd), [`docs/c4/l2-container.mmd`](docs/c4/l2-container.mmd), [`docs/c4/l3-component.mmd`](docs/c4/l3-component.mmd) — rendered in [`docs/c4/README.md`](docs/c4/README.md)
- **arc42:** [`docs/arc42/architecture-documentation.md`](docs/arc42/architecture-documentation.md)
- **ADRs:** [`0001-architectural-style`](docs/adr/0001-architectural-style.md), [`0002-data-isolation`](docs/adr/0002-data-isolation.md), [`0003-resilience-strategy`](docs/adr/0003-resilience-strategy.md)
- **OpenAPI 3.0 contract:** [`docs/openapi/contract.json`](docs/openapi/contract.json)
- **ISO 25010 scenario & utility tree:** [`docs/quality-scenario.md`](docs/quality-scenario.md)
- **STRIDE threat model:** [`docs/security-threat-model.md`](docs/security-threat-model.md)

## 5. Repository Layout

```
src/main/java/com/architecture/capstone/
├── domain/            # pure Java 21: model (FoodOrder, OrderLine, OrderStatus), vo (records), event, routing, port, exception
├── application/       # FoodOrderApplicationService, DTOs, mapper
└── infrastructure/    # presentation (REST), persistence (JPA), payment (ACL + CB), messaging, catalog, routing (decorator), config
src/test/java/com/architecture/capstone/
├── domain/            # pure unit tests (no Spring)
├── infrastructure/    # MockMvc contract, circuit breaker, rate limiter
└── ArchitectureFitnessTest.java
```
