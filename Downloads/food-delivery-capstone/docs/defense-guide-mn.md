# Хамгаалалтын гарын авлага (8–10 мин) — Food Delivery & Kitchen Routing

> Энэ файл зөвхөн танд зориулсан бэлтгэл. MR илгээхээсээ өмнө устгах эсвэл `.gitignore`-д нэмж болно.

## 0. Илгээхээс өмнө заавал хийх
- [ ] `README.md`, `docs/arc42/architecture-documentation.md` дахь `[Your Name]`, `[Your Student ID]`, `[ID]`-г бөглөх.
- [ ] Branch нэр: `git checkout -b spike/food-delivery-kitchen-routing`.
- [ ] `./mvnw clean verify` → 53 тест ногоон (BUILD SUCCESS) гэдгийг өөрийн компьютер дээр шалгах.
- [ ] ADR-уудын огноо, Status-ыг өөрийн хүссэнээр засах.
- [ ] Код бүрийг өөрөө уншиж, доорх асуултуудад өөрийн үгээр хариулж чаддаг болох.

## 1. Минут 1–2: Домэйн ба C4 L2
**Хэлэх зүйл:**
1. *Асуудал:* Захиалга олон станцад (grill, fryer, wok, beverage) хуваагдаж хийгддэг. Хуучин "Big Ball of Mud" controller-т дүрэм, SQL, төлбөрийн SDK холилдсон; төлбөрийн gateway удааширахад бүх thread гацаж бүх систем унадаг байсан.
2. *Bounded contexts* (`docs/contexts.md`): **Core** = Kitchen Order Routing (мөнгө олдог хэсэг — захиалгыг станцуудад хэрхэн хуваарилах). Supporting = Menu Catalog, Courier Dispatch. Generic = Payment (ACL-аар), Notification.
3. *C4 L2* (`docs/c4/l2-container.mmd`): Client → Reverse proxy → Spring Boot service → private PostgreSQL; төлбөр рүү Circuit Breaker-тэй; event-үүд async listener руу.

## 2. Минут 3–5: Live demo
```bash
./mvnw verify          # domain unit + MockMvc + ArchUnit бүгд ногоон
./mvnw spring-boot:run # дараа нь http://localhost:8080/swagger-ui.html
```
Swagger дээр харуулах дараалал:
1. `POST /api/v1/orders` (2 ширхэг GRL-010 + DRK-060) → **201** + `Location`. Хоёр skewer **GRILL ба WOK** руу тарсныг заа (LOAD_BALANCED Strategy).
2. Мөр бүрийг `…/prepared` → сүүлийнх нь `READY_FOR_PICKUP`. Консолд `[DISPATCH]` лог async гарсныг харуул.
3. Нэг мөрийг дахин bump → **409**. Байхгүй id → **404**. Хоосон body → **400**.
4. (Цаг байвал) `--payment.gateway.simulated-failure-rate=1.0`-аар асааж 6 захиалга → `DEFERRED_PENDING`, `/actuator/circuitbreakers` → `OPEN`.

## 3. Минут 6–8: ATAM retrospective — 3 ADR
| ADR | Нэг өгүүлбэрээр | Зардал (≥2) | Татгалзсан хувилбар |
|---|---|---|---|
| 0001 Style | Hexagonal modular monolith, ArchUnit-аар хамгаалсан | mapping кодын хэмжээ + GC; урт call stack; нэг deployable = хамтын хувь заяа | 3-tier JPA-in-domain; эхнээсээ microservices |
| 0002 Data | Context бүр өөрийн schema, aggregate = transaction, `@Version` → 409 | 409 retry ачаалал; `@ElementCollection` бүх мөрийг дахин бичдэг; cross-context JOIN байхгүй | Shared DB + `SELECT FOR UPDATE`; Event Sourcing |
| 0003 Resilience | Circuit Breaker + DEFERRED_PENDING fallback, Rate Limiter 50/s | төлөгдөөгүй хоолны санхүүгийн эрсдэл; instance тус бүрт state, тохируулга; оргил үед 429 | Зөвхөн retry; message queue-ээр async төлбөр |

**Сократын асуулт: "Энэ архитектур ямар нөхцөлд эвдрэх вэ?"** — бэлэн хариултууд:
1. **Horizontal scaling:** 3 replica болбол breaker, rate limiter JVM бүрт тусдаа → нийт хязгаар 150/s, pod-ууд өөр өөр төлөвтэй. Шийдэл: gateway түвшний rate limit, эсвэл Redis-тэй distributed limiter.
2. **In-process event bus:** listener event-ийг commit-ын дараа санах ойд боловсруулдаг. Process унавал (commit хийгдсэн ч event хүрээгүй) courier дуудагдахгүй. Шийдэл: **Transactional Outbox** + Kafka.
3. **Удаан үргэлжлэх gateway outage:** DEFERRED захиалгууд хуримтлагдаж, санхүүгийн эрсдэл өснө → deferred backlog-д alert, босго хэтэрвэл шинэ хэрэглэгчдэд DEFERRED хориглох бодлого хэрэгтэй.
4. **Маш том захиалга / өндөр contention:** нэг захиалгыг олон тогооч зэрэг bump хийвэл 409 олширно; `@ElementCollection` бүх мөрийг дахин бичдэг тул I/O өснө → line-ыг тусдаа entity болгох.
5. **Station load query:** `currentStationLoad()` бүх IN_KITCHEN захиалгыг тоолдог — олон ресторан нэг DB-д байвал удаашрана → restaurantId-ээр шүүх, index, эсвэл кэштэй read model.

## 4. Гарч болох асуултууд ба товч хариулт
- **Aggregate root яагаад `FoodOrder`?** — Мөрүүдийн төлөв (бүгд prepared үед READY) болон цуцлах дүрэм бүх мөрөөс хамаардаг тул нэг consistency boundary. `OrderLine`-ын mutator-ууд package-private — зөвхөн root өөрчилнө.
- **Value Object гэж юу вэ, жишээ?** — Identity-гүй, immutable, утгаараа тэнцүү: `Money`, `DeliveryAddress`, `StationLoad`. Constructor дотроо өөрийгөө шалгадаг (`Money` сөрөг байж болохгүй).
- **Үнийг яагаад клиентээс авдаггүй вэ?** — Tampering (STRIDE T1). Клиент зөвхөн SKU+тоо илгээнэ; үнийг Catalog-оос авч `MenuItem` snapshot болгон хөлдөөнө.
- **State pattern хаана?** — `OrderStatus` enum: төлөв бүр `successors()`-ээ мэднэ; буруу шилжилт → `IllegalOrderStateTransitionException` → 409.
- **Strategy-г Factory яаж сонгодог?** — `application.yml`-ийн `kitchen.routing.policy` → `KitchenRoutingStrategyFactory.create()` → `MeteredRoutingStrategyDecorator`-оор ороож bean болгодог (`KitchenRoutingConfiguration`).
- **Adapter ба Decorator ялгаа?** — Adapter өөр интерфейсийг (vendor `charge()`) манай port руу *хөрвүүлнэ*; Decorator *ижил* интерфейсийг хадгалж нэмэлт үүрэг (metrics) нэмнэ.
- **Domain яагаад цэвэр?** — ArchUnit `domain_must_not_depend_on_frameworks` Spring/JPA/Jackson/Resilience4j import-ыг хориглоно; CI-д тусдаа stage.
- **Event-ийг яагаад commit-ын дараа?** — Rollback болсон төлөвийг зарлахгүйн тулд (`@TransactionalEventListener`).
- **Payment decline ба outage ялгаа?** — Decline = бизнесийн шийдвэр → 402, defer хийхгүй, breaker тоолохгүй (`record-exceptions` зөвхөн `PaymentGatewayUnavailableException`). Outage = техникийн → fallback.
- **409 vs 400?** — 400: хүсэлт өөрөө буруу (validation, доод хэмжээ). 409: хүсэлт зөв ч одоогийн төлөвтэй зөрчилдөж байна (давхар bump, бэлэн болоогүй байхад pickup).
- **Бусад:** доод сагс 10,000₮, хүргэлт 3,000₮ (50,000₮-с дээш үнэгүй), нэг захиалгад 1–20 мөр.

## 5. Файл хаана байна (хурдан лавлах)
| Юу | Файл |
|---|---|
| Aggregate + Builder | `src/main/java/.../domain/model/FoodOrder.java` |
| State | `domain/model/OrderStatus.java` |
| Strategy + Factory | `domain/routing/` |
| Ports | `domain/port/` |
| Use cases | `application/FoodOrderApplicationService.java` |
| REST + алдаа | `infrastructure/presentation/` |
| Circuit Breaker + ACL | `infrastructure/payment/ResilientPaymentGatewayAdapter.java` |
| Decorator | `infrastructure/routing/MeteredRoutingStrategyDecorator.java` |
| Async listeners | `infrastructure/messaging/` |
| ArchUnit | `src/test/java/.../ArchitectureFitnessTest.java` |
