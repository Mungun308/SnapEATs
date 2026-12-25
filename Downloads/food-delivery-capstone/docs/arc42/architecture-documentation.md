# arc42 Architecture Documentation: Food Delivery & Kitchen Routing

> **Course:** ICSI304 — Software Architecture & Design (Winter 2026/2027)
> **Author / Student Name:** [Your Name]
> **Student ID:** [Your Student ID]
> **Assigned Domain:** [Domain ID] - Food Delivery & Kitchen Routing

---

## 1. Introduction and Goals

### 1.1 Requirements Overview
- **Core business goal:** Turn a customer's food order into parallel work for the right kitchen stations within
  seconds, keep every cook's queue short, and get the finished bag to a courier without waiting. The system must
  keep accepting orders even when the external payment gateway is down, because lost lunch-rush orders are lost
  revenue that cannot be recovered later.
- **Primary use cases:**

| ID | Use case | Actor | Endpoint |
|---|---|---|---|
| UC-1 | Place order: validate basket, authorize payment, route every line to a station | Customer | `POST /api/v1/orders` → 201 |
| UC-2 | Bump a ticket: mark one line prepared; last line ⇒ READY_FOR_PICKUP, courier dispatch triggered async | Station cook | `POST /api/v1/orders/{id}/lines/{lineId}/prepared` → 200 / 409 |
| UC-3 | Hand over to courier | Courier | `POST /api/v1/orders/{id}/pickup` → 200 / 409 |
| UC-4 | Confirm delivery | Courier | `POST /api/v1/orders/{id}/delivery` → 200 |
| UC-5 | Cancel before cooking (food-waste rule) | Customer | `DELETE /api/v1/orders/{id}` → 204 / 409 |
| UC-6 | Track order | Customer | `GET /api/v1/orders/{id}` → 200 / 404 |
| UC-7 | Watch station load / browse menu | Kitchen manager / Customer | `GET /api/v1/kitchen/stations/load`, `GET /api/v1/menu` |

### 1.2 Quality Goals

| Priority | Quality Attribute (ISO 25010) | Target metric / motivation |
|:---:|---|---|
| **1** | **Reliability → Fault tolerance / Availability** | A payment-gateway outage must not stop order intake: after the breaker opens, 100 % of payment calls return a DEFERRED fallback in < 5 ms without touching the gateway (see `docs/quality-scenario.md`). |
| **2** | **Performance efficiency → Time behaviour** | p99 of `POST /api/v1/orders` < 300 ms at 50 orders/s (lunch rush); intake beyond 50 orders/s is shed with 429 instead of degrading everyone. |
| **3** | **Maintainability → Modifiability & Testability** | Domain has zero framework dependencies (enforced by ArchUnit); a new routing policy is one new Strategy class + one enum constant; domain tests run in < 1 s without Spring. |

### 1.3 Stakeholders

| Role | Expectation |
|---|---|
| Customer | Order accepted fast; correct price; can cancel before cooking. |
| Station cook | Only sees tickets for own station; queue lengths balanced. |
| Courier | Notified only when the bag is really ready. |
| Kitchen manager | Live station load; routing policy switchable by configuration. |
| Instructor / reviewer | Six pillars visible in code, docs and tests. |

---

## 3. Context and Scope

### 3.1 Business Context

```mermaid
graph TD
    Customer["Customer (mobile app)"] -->|"place / cancel / track order"| System["Food Delivery & Kitchen Routing System"]
    Cook["Station cook (kitchen tablet)"] -->|"bump ticket"| System
    Courier["Courier (courier app)"] -->|"pickup / delivery"| System
    System -->|"authorize payment"| Bank["Payment Gateway (QPay / card acquirer)"]
    System -->|"OrderReadyForPickupEvent"| Dispatch["Courier Dispatch Platform"]
    System -->|"OrderRoutedToKitchenEvent"| KDS["Kitchen Display Screens"]
```

| Partner | Input to system | Output from system |
|---|---|---|
| Customer | Basket (SKUs, quantities), delivery address | Order id, totals, station-level status |
| Station cook | "Line prepared" bumps | Tickets for own station |
| Courier | Courier id at pickup, delivery confirmation | Ready notification (via Dispatch) |
| Payment Gateway | Approval code / failure | Charge request in minor units |
| Courier Dispatch | — | Ready / cancelled events |

### 3.2 Technical Context

| Channel | Protocol / format | Notes |
|---|---|---|
| Clients → service | HTTPS → reverse proxy → HTTP/1.1 JSON, OpenAPI 3.0 contract `docs/openapi/contract.json` | Errors as RFC 9457 `application/problem+json` |
| Service → DB | JDBC / PostgreSQL 5432, private Docker network | H2 in-memory for dev/test |
| Service → Payment | HTTPS (simulated client), Resilience4j Circuit Breaker | ACL translates vendor codes |
| Service → listeners | In-process Spring events, `@Async` + `@TransactionalEventListener` (after commit) | Replaceable by Kafka adapter |
| Ops → service | `/actuator/health`, `/actuator/metrics`, `/actuator/circuitbreakers` | Prometheus-ready |

---

## 4. Solution Strategy

| Quality goal / driver | Strategy | Where |
|---|---|---|
| Business rules must be explicit and testable | **Strategic DDD**: one core context (Kitchen Order Routing), supporting/generic contexts behind ports and events; **tactical DDD**: `FoodOrder` aggregate root, entity `OrderLine`, records as Value Objects, sealed domain events | `domain/` |
| Modifiability, testability | **Hexagonal architecture** (ports & adapters), domain free of Spring/JPA, verified by ArchUnit fitness functions | ADR-0001, `ArchitectureFitnessTest` |
| Flexible routing algorithms | **Strategy** + **Factory** chosen from `kitchen.routing.policy`, **Decorator** adds metrics | `domain/routing`, `infrastructure/routing` |
| Data integrity under concurrent bumps | Aggregate-level consistency, one transaction per command, optimistic locking (`@Version`) ⇒ 409 | ADR-0002 |
| Fault tolerance vs. payment outage | **Circuit Breaker** with business fallback DEFERRED_PENDING; **Rate Limiter** for load shedding | ADR-0003 |
| Loose coupling to downstream contexts | **Async event side-channel** after commit | `infrastructure/messaging` |
| Deployability | Multi-stage Docker image, GitLab CI with separate ArchUnit stage | `Dockerfile`, `.gitlab-ci.yml` |

GoF patterns used intentionally:

| Category | Pattern | Class | Problem solved |
|---|---|---|---|
| Creational | **Builder** | `FoodOrder.Builder` | Orders are assembled line by line; invariants checked once in `build()` so no invalid order can exist. |
| Creational | **Factory** | `KitchenRoutingStrategyFactory` | Config speaks the business word (`LOAD_BALANCED`), not a class name. |
| Structural | **Adapter** | `ResilientPaymentGatewayAdapter`, `JpaFoodOrderRepositoryAdapter` | Vendor API / JPA adapted to domain ports. |
| Structural | **Decorator** | `MeteredRoutingStrategyDecorator` | Adds Micrometer metrics to any routing strategy without modifying it. |
| Behavioral | **Strategy** | `KitchenRoutingStrategy` (+ CategoryBased, LoadBalanced) | Swappable station-selection algorithms. |
| Behavioral | **State** | `OrderStatus` (enum state machine) | Each state owns its legal transitions; illegal ones ⇒ 409. |

---

## 5. Building Block View

### 5.1 Level 1 — Whitebox Kitchen Routing Service

```mermaid
graph TD
    subgraph Presentation["infrastructure.presentation"]
        Controller["FoodOrderRestController / KitchenRestController"]
        Advice["GlobalExceptionHandler"]
    end
    subgraph Application["application"]
        Service["FoodOrderApplicationService"]
    end
    subgraph Domain["domain (Pure Java 21)"]
        Aggregate["FoodOrder + OrderLine"]
        VO["Value Objects (records)"]
        Routing["KitchenRoutingStrategy + Factory"]
        Ports["Ports: Repository, Payment, MenuCatalog, EventPublisher"]
    end
    subgraph Infrastructure["infrastructure (secondary adapters)"]
        AdapterDB["JpaFoodOrderRepositoryAdapter"]
        AdapterPay["ResilientPaymentGatewayAdapter"]
        AdapterMenu["InMemoryMenuCatalogAdapter"]
        AdapterEvt["SpringDomainEventPublisherAdapter + listeners"]
        Decorator["MeteredRoutingStrategyDecorator"]
    end
    Controller --> Service
    Service --> Aggregate
    Service --> Ports
    Aggregate --> Routing
    Aggregate --> VO
    AdapterDB -.->|implements| Ports
    AdapterPay -.->|implements| Ports
    AdapterMenu -.->|implements| Ports
    AdapterEvt -.->|implements| Ports
    Decorator -.->|wraps| Routing
```

| Building block | Responsibility | Depends on |
|---|---|---|
| `domain.model` | Aggregate, entity, enums (State) — all invariants | `domain.vo`, `domain.event`, `domain.routing` |
| `domain.vo` | Immutable records with self-validation | — |
| `domain.routing` | Strategy interface, implementations, Factory | `domain.model` enums, `domain.vo` |
| `domain.port` | Outbound interfaces | domain types only |
| `application` | Use-case orchestration, transactions, DTO mapping | `domain` |
| `infrastructure.*` | REST, JPA, payment, messaging, catalog, metrics, config | `application`, `domain` |

The full C4 L3 diagram is in [`docs/c4/l3-component.mmd`](../c4/l3-component.mmd).

---

## 6. Runtime View

### 6.1 UC-1 Place order (happy path and gateway outage)

```mermaid
sequenceDiagram
    autonumber
    actor Customer
    participant Ctl as FoodOrderRestController
    participant RL as RateLimiter orderIntake
    participant Svc as FoodOrderApplicationService
    participant Menu as MenuCatalogPort
    participant Agg as FoodOrder
    participant Pay as ResilientPaymentGatewayAdapter
    participant CB as CircuitBreaker paymentGateway
    participant Repo as FoodOrderRepositoryPort
    participant Bus as DomainEventPublisherPort

    Customer->>Ctl: POST /api/v1/orders
    Ctl->>RL: acquire permit
    alt no permit
        RL-->>Customer: 429 Too Many Requests
    end
    Ctl->>Svc: placeOrder(command)
    Svc->>Menu: findBySku(sku) for each line
    Svc->>Agg: FoodOrder.builder()...build()
    Note over Agg: invariants: 1..20 lines, one currency, subtotal >= 10,000 MNT
    Svc->>Pay: authorize(orderId, customer, total)
    Pay->>CB: call
    alt circuit CLOSED and gateway OK
        CB-->>Pay: approved "00"
        Pay-->>Svc: AUTHORIZED
    else gateway failing or circuit OPEN
        CB-->>Pay: fallback (no remote call when OPEN)
        Pay-->>Svc: DEFERRED_PENDING
    end
    Svc->>Agg: recordPayment(auth)
    Svc->>Repo: currentStationLoad()
    Svc->>Agg: routeToKitchen(strategy, load)
    Agg-->>Svc: IN_KITCHEN + OrderRoutedToKitchenEvent
    Svc->>Repo: save(order)
    Svc->>Bus: publish(events)
    Svc-->>Ctl: OrderView
    Ctl-->>Customer: 201 Created + Location
    Bus--)Bus: after commit, async: KDS tickets, audit
```

### 6.2 UC-2 Bump last ticket ⇒ courier dispatch (async side-channel)

```mermaid
sequenceDiagram
    autonumber
    actor Cook
    participant Ctl as FoodOrderRestController
    participant Svc as FoodOrderApplicationService
    participant Agg as FoodOrder
    participant Repo as JPA adapter
    participant Disp as CourierDispatchListener

    Cook->>Ctl: POST /orders/{id}/lines/{lineId}/prepared
    Ctl->>Svc: markLinePrepared(id, lineId)
    Svc->>Repo: findById(id)
    Svc->>Agg: markLinePrepared(lineId)
    alt line already prepared / order not IN_KITCHEN
        Agg-->>Cook: 409 Conflict (ProblemDetail)
    else last open line
        Agg-->>Svc: READY_FOR_PICKUP + OrderReadyForPickupEvent
    end
    Svc->>Repo: save(order) [@Version check]
    Svc-->>Cook: 200 OK
    Note over Disp: runs after commit on another thread
    Disp--)Disp: request nearest courier
```

---

## 7. Deployment View

```mermaid
graph TD
    Client["Mobile / tablet clients"] -->|"HTTPS 443"| Ingress["Reverse proxy / Ingress (TLS)"]
    subgraph Host["Docker host / Kubernetes node"]
        subgraph Net["private bridge network"]
            App["kitchen-routing container<br/>eclipse-temurin:21-jre, non-root uid 1001<br/>port 8080, HEALTHCHECK /actuator/health"]
            PG[("postgres:16-alpine<br/>kitchen_core_db<br/>no published port")]
        end
    end
    Ingress -->|"HTTP 8080"| App
    App -->|"JDBC 5432"| PG
    App -->|"HTTPS"| PayGW["Payment Gateway (internet)"]
    CI["GitLab CI: compile, test, ArchUnit, package, docker build"] -->|"push image"| Registry["GitLab Container Registry"]
    Registry -->|"pull"| App
```

| Node / artifact | Details |
|---|---|
| `Dockerfile` | Stage 1 `maven:3.9-temurin-21` runs `mvn verify` (image cannot be built if tests or ArchUnit fail) and extracts Spring Boot layers; stage 2 JRE-only, non-root. |
| `docker-compose.yml` | App + PostgreSQL with profile `postgres`; DB reachable only on the internal network. |
| Configuration | `KITCHEN_ROUTING_POLICY`, `PAYMENT_GATEWAY_SIMULATED_FAILURE_RATE`, `DB_URL/USER/PASSWORD` via environment. |
| Scaling | Stateless service ⇒ horizontal replicas behind the ingress; note that the Resilience4j breaker and rate limiter are **per instance** (see ADR-0003 costs). |

---

## 8. Cross-cutting Concepts

| Concept | Decision |
|---|---|
| **Domain model purity** | `domain` imports only `java.*`. Enforced by `ArchitectureFitnessTest` (no Spring, JPA, Jackson, Resilience4j, Micrometer, Swagger). |
| **Validation (two levels)** | Syntactic: Bean Validation on request DTOs ⇒ 400. Semantic: Value Object constructors and aggregate invariants ⇒ `InvalidOrderException` 400 / `IllegalOrderStateTransitionException` 409. |
| **Error handling** | `GlobalExceptionHandler` returns RFC 9457 `ProblemDetail` (`type`, `title`, `status`, `detail`): 400, 402, 404, 409, 429. |
| **Transactions & consistency** | One aggregate per transaction (`@Transactional` on the application service). Optimistic locking via `@Version` on `FoodOrderJpaEntity`; concurrent bump of the same order ⇒ 409 "Concurrent modification". |
| **Domain events** | Collected inside the aggregate, drained by `pullDomainEvents()`, published through a port, delivered `@Async` **after commit** so no listener sees a rolled-back state. |
| **Money** | `BigDecimal` with currency scale, `HALF_EVEN` rounding, no cross-currency arithmetic; gateway receives minor units. |
| **Resilience** | Circuit breaker `paymentGateway` (count window 10, min 5 calls, 50 % failure / 80 % slow calls > 2 s, 10 s open, 3 half-open probes); rate limiter `orderIntake` 50 req/s, no waiting. |
| **Observability** | Actuator health incl. circuit breaker / rate limiter state; Micrometer counter `kitchen.routing.decisions{station,policy}`; dedicated `AUDIT` logger for every domain event. |
| **Security** | See `docs/security-threat-model.md` (STRIDE). Non-root container, DB not exposed, input size limits, no PII in logs beyond ids. |
| **Testing** | Pyramid: pure domain unit tests (ms), MockMvc contract tests for every status code, Resilience4j behaviour tests, ArchUnit fitness functions — all run by `./mvnw verify` and in CI. |
