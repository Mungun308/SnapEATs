# ISO 25010 Quality Attribute Scenario: Reliability → Fault Tolerance

**Characteristic:** Reliability (ISO/IEC 25010) — sub-characteristics *Fault tolerance* and *Availability*.
**Tactics:** Circuit Breaker, graceful degradation (business fallback), load shedding (rate limiter).
**Decision record:** [ADR-0003](adr/0003-resilience-strategy.md).

## 1. Six-part Scenario

| Dimension | Specification & Metric |
|---|---|
| **Source** | External third-party Payment Gateway (QPay / card acquirer) used by `ResilientPaymentGatewayAdapter`. |
| **Stimulus** | Gateway starts timing out: ≥ 50 % of authorization calls fail (or ≥ 80 % exceed 2 s) while customers keep submitting `POST /api/v1/orders`. |
| **Environment** | Normal operation, weekday lunch peak (~50 orders/s), 1 service instance, circuit initially CLOSED. |
| **Artifact** | `PaymentPort` → `ResilientPaymentGatewayAdapter` → Resilience4j circuit breaker `paymentGateway`; order placement use case `FoodOrderApplicationService.placeOrder`. |
| **Response** | After 5 calls in the sliding window with ≥ 50 % failures the circuit trips to **OPEN**; subsequent calls are short-circuited (gateway not contacted) and the fallback returns `DEFERRED_PENDING`; the order is still routed to kitchen stations and answered with **201**. After 10 s the breaker goes HALF_OPEN and closes again after 3 successful probes. |
| **Response Measure** | (a) Circuit OPEN after ≤ 5 failing calls; (b) 100 % of calls while OPEN return a fallback in **< 5 ms** (test asserts < 50 ms on shared CI); (c) **0** calls reach the gateway while OPEN; (d) 0 worker threads blocked on the gateway; (e) order-intake success rate stays ≥ 99 % during the outage. |

### How it is verified
- `PaymentCircuitBreakerTest.failing_gateway_opens_circuit_and_fallback_short_circuits` — measures (a), (b), (c).
- Live demo: set `PAYMENT_GATEWAY_SIMULATED_FAILURE_RATE=1.0`, place 6 orders, watch
  `GET /actuator/circuitbreakers` show `OPEN` and orders return `"paymentStatus": "DEFERRED_PENDING"`.

## 2. Secondary Scenario: Performance Efficiency → Capacity (load shedding)

| Dimension | Specification & Metric |
|---|---|
| Source | Mobile clients retrying after an outage (retry storm) |
| Stimulus | 200 `POST /api/v1/orders` per second for 30 s |
| Environment | Recovering from degraded mode |
| Artifact | Rate limiter `orderIntake` on `FoodOrderRestController.placeOrder` |
| Response | Requests above 50/s are rejected immediately with 429 ProblemDetail; kitchen endpoints unaffected |
| Response Measure | 429 returned in < 10 ms; p99 of `POST /orders/{id}/lines/{lineId}/prepared` stays < 200 ms |

Verified by `OrderIntakeRateLimiterTest`.

## 3. Utility Tree (ATAM)

Priority = (Business importance, Technical difficulty), H/M/L.

```mermaid
graph LR
    U["Utility"] --> R["Reliability"]
    U --> P["Performance efficiency"]
    U --> M["Maintainability"]
    U --> S["Security"]

    R --> R1["Fault tolerance:<br/>payment gateway down → orders still accepted,<br/>fallback < 5 ms  (H,H)"]
    R --> R2["Data integrity:<br/>concurrent bumps never lose an update → 409  (H,M)"]
    P --> P1["Time behaviour:<br/>p99 POST /orders < 300 ms at 50 rps  (H,M)"]
    P --> P2["Capacity:<br/>> 50 rps shed with 429 in < 10 ms  (M,L)"]
    M --> M1["Modifiability:<br/>new routing policy = 1 class + 1 enum, < 1 day  (H,L)"]
    M --> M2["Testability:<br/>domain tests without Spring < 1 s  (M,L)"]
    S --> S1["Integrity:<br/>only the order's lines can be bumped; validated input  (M,M)"]
```

| ID | Attribute refinement | Scenario | (Importance, Difficulty) |
|---|---|---|---|
| R1 | Fault tolerance | Primary scenario above | **(H, H)** |
| R2 | Data integrity | Two cooks bump last lines concurrently → one 409, no lost update | (H, M) |
| P1 | Time behaviour | 50 orders/s, p99 < 300 ms | (H, M) |
| P2 | Capacity | Retry storm shed with 429 | (M, L) |
| M1 | Modifiability | Add `SKILL_BASED` routing policy in < 1 day, no change to `FoodOrder` | (H, L) |
| M2 | Testability | Domain unit suite < 1 s, no Spring | (M, L) |
| S1 | Integrity | Malformed / oversized bodies rejected with 400 | (M, M) |

### Sensitivity points & trade-offs (for the ATAM retrospective)
- **Sensitivity:** breaker `minimum-number-of-calls`, `failure-rate-threshold`, `slow-call-duration-threshold`.
- **Trade-off R1 ↔ business risk:** higher availability (cook during outage) costs unpaid-meal risk.
- **Trade-off R2 ↔ P1:** optimistic locking keeps integrity but adds retries (latency) under contention.
- **Risk:** per-instance breaker/limiter state when scaling horizontally (ADR-0003 cost 2).
