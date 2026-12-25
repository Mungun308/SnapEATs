# Strategic Domain-Driven Design: Bounded Contexts & Ubiquitous Language

**Domain:** Food Delivery & Kitchen Routing  
**Problem space:** A cloud-kitchen / restaurant platform receives food orders from a mobile app, must split every
order into station tickets (grill, fryer, wok, ...) so the kitchen cooks in parallel, and must hand ready bags to
couriers as fast as possible. The money-making differentiator is **how well orders are routed through the
kitchen** - that is the core domain.

## 1. Subdomains and Bounded Contexts

| # | Bounded Context | Subdomain type | Responsibility | Data ownership | In this repo |
|---|---|---|---|---|---|
| 1 | **Kitchen Order Routing** | **Core** | Accept orders, enforce basket rules, route each line to a kitchen station, track preparation until READY_FOR_PICKUP, hand-over, delivery, cancellation | `kitchen_core_db` (tables `food_orders`, `order_lines`) - private | Fully implemented (`domain/`, `application/`, `infrastructure/`) |
| 2 | **Menu Catalog** | Supporting | Menu items, prices, category -> capable stations | `catalog_db` | Port `MenuCatalogPort` + in-memory adapter |
| 3 | **Courier Dispatch** | Supporting | Find nearest courier when an order is ready; release courier on cancel | `dispatch_db` | Async listener `CourierDispatchListener` (event consumer) |
| 4 | **Payment** | Generic | Authorize / capture / refund through an external gateway (QPay, card acquirer) | Owned by vendor | Port `PaymentPort` + `ResilientPaymentGatewayAdapter` (ACL) |
| 5 | **Notification & Audit** | Generic | Kitchen Display screens, audit log, customer push | log store | `KitchenDisplayListener`, `AuditTrailListener` |

Only context 1 contains rich business logic. Contexts 2-5 are reached exclusively through **ports** (interfaces in
`domain/port`) or **domain events**, so each can later become its own service without touching the core.

## 2. Context Map

```mermaid
graph LR
    subgraph Core["Core Domain"]
        KOR["Kitchen Order Routing<br/>(FoodOrder aggregate)"]
    end
    CAT["Menu Catalog<br/>(Supporting)"]
    DSP["Courier Dispatch<br/>(Supporting)"]
    PAY["Payment Gateway<br/>(Generic, external vendor)"]
    NTF["Notification & Audit<br/>(Generic)"]

    CAT -->|"U/D Customer-Supplier<br/>MenuCatalogPort"| KOR
    KOR -->|"U/D Published Language<br/>OrderReadyForPickupEvent, OrderCancelledEvent"| DSP
    KOR -->|"Conformist avoided:<br/>Anti-Corruption Layer<br/>(ResilientPaymentGatewayAdapter)"| PAY
    KOR -->|"Published events<br/>(async side-channel)"| NTF
```

| Relationship | Upstream (U) | Downstream (D) | Pattern | Why |
|---|---|---|---|---|
| Catalog -> Routing | Menu Catalog | Kitchen Order Routing | Customer-Supplier | Routing needs prices and categories; catalog team plans for our needs. Price is **copied** into the order (`MenuItem` snapshot) so later price changes never alter a placed order. |
| Routing -> Dispatch | Kitchen Order Routing | Courier Dispatch | Published Language (domain events) | Dispatch reacts to `OrderReadyForPickupEvent`; Routing never calls Dispatch synchronously. |
| Routing -> Payment | Payment vendor | Kitchen Order Routing | **Anti-Corruption Layer** | Vendor speaks `responseCode "00"`, minor units, transaction ids. The adapter translates into `PaymentAuthorization(AUTHORIZED / DEFERRED_PENDING)`. |
| Routing -> Notification | Kitchen Order Routing | Notification & Audit | Open Host / events | Fire-and-forget; failures there never fail an order. |

## 3. Ubiquitous Language Glossary

| Term | Type (code) | Definition & invariants |
|---|---|---|
| **Food Order** | Aggregate Root `FoodOrder` | A customer's request for food to one address. 1..20 lines, one currency, subtotal >= 10,000 MNT. Owns its lines; all changes go through the root. Lifecycle: `PLACED -> IN_KITCHEN -> READY_FOR_PICKUP -> PICKED_UP -> DELIVERED`, or `CANCELLED` from PLACED / IN_KITCHEN. |
| **Order Line / Kitchen Ticket** | Entity `OrderLine` | One menu item x quantity inside an order. Routed to exactly one station once; prepared exactly once. |
| **Kitchen Station** | Enum `KitchenStation` | Physical cooking position: GRILL, FRYER, WOK, COLD_PREP, PASTRY, BEVERAGE. |
| **Menu Category** | Enum `MenuCategory` | Item class (BURGER, NOODLES, ...) with an ordered list of *capable stations*; first = primary. |
| **Routing Policy** | Enum `RoutingPolicy` + Strategy | Rule deciding the station for a line: CATEGORY_BASED (always primary) or LOAD_BALANCED (least-loaded capable station). |
| **Station Load** | Value Object `StationLoad` | Snapshot: number of QUEUED lines per station across all orders IN_KITCHEN. |
| **Minimum Basket** | Constant `FoodOrder.MINIMUM_SUBTOTAL` | 10,000 MNT. Below it the order is rejected (delivery would lose money). |
| **Delivery Fee** | Derived `FoodOrder.deliveryFee()` | 3,000 MNT; free when subtotal >= 50,000 MNT. |
| **Money** | Value Object `Money` (record) | Non-negative amount + ISO currency, scale = currency minor units, no cross-currency arithmetic. |
| **Delivery Address** | Value Object `DeliveryAddress` | Street, district, WGS84 lat/long (validated ranges). |
| **Menu Item (snapshot)** | Value Object `MenuItem` | SKU, name, category, unit price frozen at order time. |
| **Payment Authorization** | Value Object `PaymentAuthorization` | Core-domain view of the payment outcome: AUTHORIZED or DEFERRED_PENDING (gateway down, capture later). |
| **Deferred Payment** | `PaymentStatus.DEFERRED_PENDING` | Business decision: during a payment outage we still cook; capture is retried later. |
| **Bump (a ticket)** | `FoodOrder.markLinePrepared()` | Cook marks a line done on the Kitchen Display. Bumping twice is a conflict. |
| **Ready for Pickup** | `OrderStatus.READY_FOR_PICKUP` | Every line prepared; bag is on the pickup shelf. |
| **Hand-over** | `FoodOrder.handOverToCourier()` | Courier takes the bag; only allowed when READY_FOR_PICKUP. |
| **Food-waste rule** | invariant in `FoodOrder.cancel()` | An order cannot be cancelled once any line has been prepared. |

### Domain Events (published language)

| Event | Raised when | Consumers |
|---|---|---|
| `OrderRoutedToKitchenEvent` | Order paid/deferred and all lines ticketed to stations | Kitchen Display System, Audit |
| `OrderReadyForPickupEvent` | Last line bumped | Courier Dispatch, Audit |
| `OrderPickedUpEvent` | Courier took the bag | Audit (customer tracking) |
| `OrderDeliveredEvent` | Courier confirmed delivery | Audit, Billing capture |
| `OrderCancelledEvent` (`refundRequired`) | Cancelled before cooking | Courier Dispatch (release), Billing refund, Audit |
