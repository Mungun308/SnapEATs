# STRIDE Threat Model — Food Delivery & Kitchen Routing

## 1. Scope and Data-Flow Diagram

Assets: order data (customer id, delivery address = personal data), order state (drives food production and
courier dispatch), payment references, availability of order intake during lunch peak.

```mermaid
graph LR
    C["Customer app"] -->|"TB1: Internet / HTTPS"| GW["Reverse proxy (TLS)"]
    K["Kitchen tablet"] -->|"TB1"| GW
    R["Courier app"] -->|"TB1"| GW
    GW -->|"TB2: DMZ → app network"| API["Kitchen Routing Service"]
    API -->|"TB3: private network"| DB[("PostgreSQL kitchen_core_db")]
    API -->|"TB4: outbound Internet"| PAY["Payment Gateway"]
    API -->|"in-process"| EVT["Event listeners / logs"]
```

Trust boundaries: **TB1** public Internet → proxy, **TB2** proxy → service, **TB3** service → database,
**TB4** service → external payment vendor.

## 2. STRIDE Analysis

Status: ✅ implemented in this repo · 🟡 partially · ⏳ planned (production hardening, outside capstone scope).

| # | STRIDE | Threat (element) | Impact | Mitigation | Status |
|---|---|---|---|---|---|
| S1 | **Spoofing** | Attacker calls `POST /orders/{id}/pickup` pretending to be a courier and steals food | Lost goods, wrong delivery | OAuth2/OIDC JWT at the proxy + Spring Security resource server; role claims `CUSTOMER`, `COOK`, `COURIER`; courier id taken from token, not body | ⏳ |
| S2 | Spoofing | Fake payment gateway (DNS hijack) approves charges | Unpaid orders | TLS with certificate validation to the gateway; gateway base URL from configuration, not user input | 🟡 (simulated client) |
| T1 | **Tampering** | Client sends manipulated prices in the order body | Revenue loss | Request contains only SKU + quantity; price is taken from `MenuCatalogPort` and frozen in `MenuItem` snapshot | ✅ |
| T2 | Tampering | Concurrent / replayed bump requests corrupt state | Order never ready, or ready too early | Aggregate invariants (`markPrepared` once), `OrderStatus` state machine, optimistic locking `@Version` ⇒ 409 | ✅ |
| T3 | Tampering | Direct database modification bypassing rules | Food-waste rule bypassed | Private schema, DB has no published port (compose), separate credentials per context (ADR-0002) | ✅ |
| R1 | **Repudiation** | Customer claims "I never cancelled" / cook denies bumping | Disputes, refunds | `AuditTrailListener` logs every domain event with event id, order id, timestamp; add authenticated actor id once S1 is done | 🟡 |
| I1 | **Information disclosure** | Order enumeration via `GET /orders/{id}` reveals addresses | Privacy breach (personal data) | Random UUIDv4 ids (non-guessable); ⏳ ownership check (customer may read only own orders) after S1 | 🟡 |
| I2 | Information disclosure | Stack traces / SQL in error responses | Recon for attacker | `GlobalExceptionHandler` returns RFC 9457 ProblemDetail with business message only; no stack traces | ✅ |
| I3 | Information disclosure | Actuator exposes internals | Recon | Only `health,info,metrics,circuitbreakers,ratelimiters` exposed; ⏳ move actuator to separate management port not routed by the proxy | 🟡 |
| D1 | **Denial of service** | Order flood / retry storm exhausts threads | No orders at lunch peak | Resilience4j RateLimiter `orderIntake` (50/s ⇒ 429); proxy-level per-IP limits ⏳ | ✅ / ⏳ |
| D2 | Denial of service | Slow payment gateway blocks worker threads (cascading failure) | Whole service down | Circuit breaker + fast fallback (ADR-0003); virtual threads enabled | ✅ |
| D3 | Denial of service | Huge request bodies (10,000 lines) | Memory exhaustion | `@Size(max=20)` lines, `@Size` on strings, quantity 1..20, aggregate `MAX_LINES` | ✅ |
| E1 | **Elevation of privilege** | Customer calls cook endpoint `…/lines/{lineId}/prepared` to fast-forward own order | Order marked ready without food | Role-based authorization per endpoint (`COOK` only) | ⏳ |
| E2 | Elevation of privilege | Container breakout as root | Host compromise | Runtime image runs as non-root uid 1001, JRE-only image, no build tools in final stage | ✅ |

## 3. Residual Risks and Next Steps
1. **Authentication/authorization (S1, E1, I1)** is the largest residual risk; it is deliberately left to the
   gateway/IdP integration because the capstone focuses on architecture. Plan: Keycloak + `spring-boot-starter-oauth2-resource-server`, method security on controllers.
2. Dependency scanning (OWASP Dependency-Check / GitLab SAST) to be added as a CI stage.
3. Secrets (DB password) are environment variables in compose; production should use a secret store.
