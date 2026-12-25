# C4 Model (Mermaid)

Source files: `l1-context.mmd`, `l2-container.mmd`, `l3-component.mmd` (raw Mermaid, renderable with mermaid-cli). They are embedded below so GitLab renders them.

## Level 1 - System Context

```mermaid
%% C4 Level 1 - System Context: Food Delivery & Kitchen Routing
graph TD
    Customer["Customer<br/>[Person]<br/>Orders food via mobile app"]
    Cook["Station Cook<br/>[Person]<br/>Bumps tickets on Kitchen Display"]
    Courier["Courier<br/>[Person]<br/>Picks up and delivers bags"]
    Manager["Kitchen Manager<br/>[Person]<br/>Watches station load"]

    System["Food Delivery & Kitchen Routing System<br/>[Software System]<br/>Accepts orders, routes lines to kitchen stations,<br/>tracks preparation, hands over to couriers"]

    Payment["Payment Gateway<br/>[External System]<br/>QPay / card acquirer"]
    Dispatch["Courier Dispatch Platform<br/>[External / Supporting System]<br/>Assigns nearest courier"]
    KDS["Kitchen Display Screens<br/>[External System]<br/>Per-station ticket screens"]

    Customer -->|"Places / cancels orders<br/>HTTPS JSON"| System
    Cook -->|"Marks lines prepared<br/>HTTPS JSON"| System
    Courier -->|"Confirms pickup & delivery<br/>HTTPS JSON"| System
    Manager -->|"Reads station load<br/>HTTPS JSON"| System
    System -->|"Authorizes payment<br/>HTTPS, circuit-breaker protected"| Payment
    System -->|"OrderReadyForPickupEvent<br/>async"| Dispatch
    System -->|"OrderRoutedToKitchenEvent<br/>async"| KDS

    classDef system fill:#1168bd,stroke:#0b4884,color:#ffffff
    classDef person fill:#08427b,stroke:#052e56,color:#ffffff
    classDef external fill:#999999,stroke:#6b6b6b,color:#ffffff
    class System system
    class Customer,Cook,Courier,Manager person
    class Payment,Dispatch,KDS external
```

## Level 2 - Container

```mermaid
%% C4 Level 2 - Container diagram
graph TD
    Client["Mobile App / Kitchen Tablet / Courier App<br/>[Container: client apps]"]
    Gateway["Reverse Proxy / Ingress<br/>[Container: nginx, TLS termination, port 443]"]

    subgraph Boundary["Food Delivery & Kitchen Routing System"]
        API["Kitchen Routing Service<br/>[Container: Spring Boot 3, Java 21, port 8080]<br/>REST API + Hexagonal domain + Resilience4j"]
        DB[("Kitchen Core Database<br/>[Container: PostgreSQL 16]<br/>food_orders, order_lines - private schema")]
        Bus["In-process Domain Event Multicaster<br/>[Container: Spring ApplicationEvents, @Async after-commit]"]
        Workers["Event Listeners<br/>[Components: KDS, Courier Dispatch, Audit]"]
    end

    Payment["Payment Gateway<br/>[External System]"]
    Dispatch["Courier Dispatch Platform<br/>[External System]"]
    Prom["Monitoring<br/>[Prometheus / Actuator scraping]"]

    Client -->|"HTTPS / JSON"| Gateway
    Gateway -->|"HTTP /api/v1/**"| API
    API -->|"JDBC 5432 (private network only)"| DB
    API -->|"publish DomainEvent"| Bus
    Bus -->|"async, after commit"| Workers
    Workers -->|"dispatch request"| Dispatch
    API -->|"HTTPS + Circuit Breaker"| Payment
    Prom -->|"GET /actuator/metrics, /actuator/health"| API
```

## Level 3 - Component (Kitchen Routing Service)

```mermaid
%% C4 Level 3 - Component diagram of the Kitchen Routing Service (Hexagonal)
graph TD
    Client["HTTP Client"]

    subgraph Presentation["infrastructure.presentation (Primary / driving adapters)"]
        OrderCtl["FoodOrderRestController<br/>@RateLimiter orderIntake"]
        KitchenCtl["KitchenRestController"]
        Errors["GlobalExceptionHandler<br/>RFC 9457 ProblemDetail"]
    end

    subgraph Application["application (Use cases)"]
        Service["FoodOrderApplicationService<br/>@Transactional orchestration"]
        Mapper["OrderViewMapper / DTOs"]
    end

    subgraph Domain["domain (Pure Java 21 - hexagon core)"]
        Aggregate["FoodOrder (Aggregate Root)<br/>+ Builder"]
        Line["OrderLine (Entity)"]
        State["OrderStatus (State)"]
        VO["Value Objects (records)<br/>Money, DeliveryAddress, StationLoad ..."]
        Strategy["KitchenRoutingStrategy (Strategy)<br/>CategoryBased / LoadBalanced"]
        Factory["KitchenRoutingStrategyFactory"]
        Events["Domain Events (sealed)"]
        RepoPort["FoodOrderRepositoryPort"]
        PayPort["PaymentPort"]
        MenuPort["MenuCatalogPort"]
        EvtPort["DomainEventPublisherPort"]
    end

    subgraph Secondary["infrastructure (Secondary / driven adapters)"]
        JpaAdapter["JpaFoodOrderRepositoryAdapter<br/>+ JPA entity + mapper"]
        PayAdapter["ResilientPaymentGatewayAdapter<br/>Adapter + ACL + @CircuitBreaker"]
        GatewayClient["ExternalPaymentGatewayClient"]
        MenuAdapter["InMemoryMenuCatalogAdapter"]
        Publisher["SpringDomainEventPublisherAdapter"]
        Listeners["KitchenDisplay / CourierDispatch / AuditTrail listeners"]
        Decorator["MeteredRoutingStrategyDecorator (Decorator)"]
    end

    DB[("PostgreSQL / H2")]
    Gateway["Payment Gateway"]

    Client --> OrderCtl
    Client --> KitchenCtl
    OrderCtl --> Service
    KitchenCtl --> Service
    Service --> Mapper
    Service --> Aggregate
    Aggregate --> Line
    Aggregate --> State
    Aggregate --> VO
    Aggregate --> Strategy
    Aggregate --> Events
    Factory --> Strategy
    Service --> RepoPort
    Service --> PayPort
    Service --> MenuPort
    Service --> EvtPort

    JpaAdapter -. implements .-> RepoPort
    PayAdapter -. implements .-> PayPort
    MenuAdapter -. implements .-> MenuPort
    Publisher -. implements .-> EvtPort
    Decorator -. wraps .-> Strategy

    JpaAdapter --> DB
    PayAdapter --> GatewayClient --> Gateway
    Publisher --> Listeners

    style Aggregate fill:#EFF6FF,stroke:#2563EB,stroke-width:2px
    style DB fill:#F0FDF4,stroke:#16A34A,stroke-width:2px
```
