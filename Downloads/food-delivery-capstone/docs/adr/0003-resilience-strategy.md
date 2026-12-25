# ADR-0003: Circuit Breaker with Deferred Payment, Intake Rate Limiter

## Status
Accepted (2026-12-20)

## Context
Observed in the prototype during a Friday lunch rush:

- The payment gateway's p99 latency rose from 300 ms to 10 s. Every `POST /orders` thread waited on it; Tomcat's
  200 worker threads were exhausted within ~20 s, and *all* endpoints — including cooks bumping tickets for
  already-paid orders — returned 503. A partner outage became our outage (cascading failure).
- After the gateway recovered, the mobile app's retries produced a spike of ~4x normal traffic that knocked the
  service over again (retry storm).

Business input from the restaurant owner: *"If the bank is down, cook the food anyway for known customers and
charge later; losing the order is worse than a small risk of an unpaid meal."*

## Decision
1. **Circuit Breaker** (Resilience4j `paymentGateway`) around `ResilientPaymentGatewayAdapter.authorize()`:
   count-based window 10 calls, minimum 5 calls, open at 50 % failures **or** 80 % slow calls (> 2 s), stay OPEN
   10 s, then HALF_OPEN with 3 trial calls. Only `PaymentGatewayUnavailableException` (timeouts / 5xx) is
   recorded; a business decline is translated to `PaymentDeclinedException` (402) and never deferred.
2. **Business fallback** `deferPayment(...)`: returns `PaymentAuthorization(DEFERRED_PENDING)`; the order is
   routed to the kitchen normally and capture is queued for retry. When OPEN, the gateway is not called at all
   (`CallNotPermittedException` fallback), response in microseconds.
3. **Rate Limiter** `orderIntake` on `POST /api/v1/orders`: 50 permits/s, zero wait; excess requests get
   **429 ProblemDetail** immediately (load shedding protects the kitchen endpoints from retry storms).
4. Breaker and limiter state exposed via `/actuator/health` and `/actuator/circuitbreakers`.

Verified by `PaymentCircuitBreakerTest` (breaker opens after 5 failures; 6th call does not reach the gateway and
returns fast) and `OrderIntakeRateLimiterTest` (3rd request in the window ⇒ 429).

## Consequences

### Positive Consequences
- Gateway outages no longer exhaust worker threads; kitchen and courier endpoints stay available.
- Orders keep flowing during outages (quality goal 1); degraded mode is explicit in the data (`paymentStatus`).
- Retry storms are shed at the door instead of degrading every user.

### Operational Costs Accepted
1. **Financial risk and reconciliation work:** DEFERRED_PENDING orders are cooked before money is secured. Some
   later captures will fail (insufficient funds), creating unpaid meals and a manual reconciliation queue for
   finance; a capture-retry job and an alert on deferred backlog are needed.
2. **Per-instance state and tuning effort:** Resilience4j keeps breaker and limiter state in each JVM. With 3
   replicas the effective intake limit is 150/s and each instance opens its breaker independently, so behaviour
   differs between pods. Thresholds (window size, 2 s slow-call limit) must be re-tuned when traffic changes —
   too sensitive causes false opens (needless deferrals), too lax re-introduces thread exhaustion.
3. **Rejected customers at peak:** legitimate orders above 50/s receive 429; the mobile app needs back-off with
   jitter and a friendly "kitchen busy" message, otherwise customers perceive the service as broken.

## Rejected Alternatives
- **Retry with exponential back-off only (no breaker):** improves success for short blips, but during a long
  outage each request still holds a thread for `attempts × timeout`, amplifying load on a struggling gateway.
  This is the failure we observed; rejected.
- **Asynchronous payment via a message queue (order → `PENDING_PAYMENT`, kitchen waits for event):** most robust
  decoupling, but requires broker operations and makes every order wait for the queue even when the gateway is
  healthy, adding latency to the core flow. Kept as future evolution if outages become frequent.
