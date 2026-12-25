package com.architecture.capstone.domain.model;

import com.architecture.capstone.domain.event.DomainEvent;
import com.architecture.capstone.domain.event.OrderCancelledEvent;
import com.architecture.capstone.domain.event.OrderDeliveredEvent;
import com.architecture.capstone.domain.event.OrderPickedUpEvent;
import com.architecture.capstone.domain.event.OrderReadyForPickupEvent;
import com.architecture.capstone.domain.event.OrderRoutedToKitchenEvent;
import com.architecture.capstone.domain.exception.IllegalOrderStateTransitionException;
import com.architecture.capstone.domain.exception.InvalidOrderException;
import com.architecture.capstone.domain.exception.OrderLineNotFoundException;
import com.architecture.capstone.domain.routing.KitchenRoutingStrategy;
import com.architecture.capstone.domain.vo.CourierId;
import com.architecture.capstone.domain.vo.CustomerId;
import com.architecture.capstone.domain.vo.DeliveryAddress;
import com.architecture.capstone.domain.vo.MenuItem;
import com.architecture.capstone.domain.vo.Money;
import com.architecture.capstone.domain.vo.OrderId;
import com.architecture.capstone.domain.vo.OrderLineId;
import com.architecture.capstone.domain.vo.PaymentAuthorization;
import com.architecture.capstone.domain.vo.Quantity;
import com.architecture.capstone.domain.vo.StationLoad;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * <b>Aggregate Root</b> of the Kitchen Order Routing core context.
 *
 * <p>Invariants enforced here (and only here):
 * <ol>
 *   <li>An order has 1..{@value #MAX_LINES} lines, all priced in one currency.</li>
 *   <li>Subtotal must reach the minimum basket of 10,000 MNT.</li>
 *   <li>Payment must be recorded (authorized or deferred) before the kitchen receives tickets.</li>
 *   <li>Every line is routed to exactly one station; the order becomes READY_FOR_PICKUP only when
 *       every line is PREPARED.</li>
 *   <li>An order cannot be cancelled once the kitchen has prepared any line (food waste rule).</li>
 * </ol>
 * Lifecycle transitions are delegated to the {@link OrderStatus} State machine.
 */
public final class FoodOrder {

    public static final int MAX_LINES = 20;
    public static final Money MINIMUM_SUBTOTAL = Money.mnt(10_000);
    public static final Money DELIVERY_FEE = Money.mnt(3_000);
    public static final Money FREE_DELIVERY_THRESHOLD = Money.mnt(50_000);

    private final OrderId id;
    private final CustomerId customerId;
    private final DeliveryAddress deliveryAddress;
    private final List<OrderLine> lines;
    private final Instant placedAt;
    private final Long version;
    private OrderStatus status;
    private PaymentAuthorization payment;
    private CourierId courierId;
    private final List<DomainEvent> domainEvents = new ArrayList<>();
    private final Clock clock;

    private FoodOrder(OrderId id, CustomerId customerId, DeliveryAddress deliveryAddress, List<OrderLine> lines,
                      OrderStatus status, PaymentAuthorization payment, CourierId courierId, Instant placedAt,
                      Long version, Clock clock) {
        this.id = Objects.requireNonNull(id);
        this.customerId = Objects.requireNonNull(customerId);
        this.deliveryAddress = Objects.requireNonNull(deliveryAddress);
        this.lines = new ArrayList<>(lines);
        this.status = Objects.requireNonNull(status);
        this.payment = payment == null ? PaymentAuthorization.notAttempted() : payment;
        this.courierId = courierId;
        this.placedAt = Objects.requireNonNull(placedAt);
        this.version = version;
        this.clock = clock;
    }

    // ------------------------------------------------------------------ creation (GoF Builder)

    public static Builder builder() {
        return new Builder();
    }

    /**
     * GoF <b>Builder</b> (Creational): assembles a valid order step by step and checks all creation
     * invariants in {@link #build()}, so a half-built FoodOrder can never exist.
     */
    public static final class Builder {
        private CustomerId customerId;
        private DeliveryAddress deliveryAddress;
        private final List<OrderLine> lines = new ArrayList<>();
        private Clock clock = Clock.systemUTC();

        private Builder() {
        }

        public Builder customer(CustomerId customerId) {
            this.customerId = customerId;
            return this;
        }

        public Builder deliverTo(DeliveryAddress address) {
            this.deliveryAddress = address;
            return this;
        }

        public Builder addLine(MenuItem item, Quantity quantity) {
            lines.add(OrderLine.newLine(item, quantity));
            return this;
        }

        public Builder clock(Clock clock) {
            this.clock = Objects.requireNonNull(clock);
            return this;
        }

        public FoodOrder build() {
            if (customerId == null) throw new InvalidOrderException("Order requires a customer");
            if (deliveryAddress == null) throw new InvalidOrderException("Order requires a delivery address");
            if (lines.isEmpty()) throw new InvalidOrderException("Order must contain at least one line");
            if (lines.size() > MAX_LINES) throw new InvalidOrderException("Order may contain at most " + MAX_LINES + " lines");
            var currency = lines.get(0).item().unitPrice().currency();
            if (lines.stream().anyMatch(l -> !l.item().unitPrice().currency().equals(currency))) {
                throw new InvalidOrderException("All order lines must be priced in the same currency");
            }
            FoodOrder order = new FoodOrder(OrderId.newId(), customerId, deliveryAddress, lines, OrderStatus.PLACED,
                    PaymentAuthorization.notAttempted(), null, clock.instant(), null, clock);
            if (order.subtotal().isLessThan(MINIMUM_SUBTOTAL)) {
                throw new InvalidOrderException("Minimum order subtotal is " + MINIMUM_SUBTOTAL.amount()
                        + " " + MINIMUM_SUBTOTAL.currency() + " (was " + order.subtotal().amount() + ")");
            }
            return order;
        }
    }

    /** Reconstitution from persistence. No invariants re-run and no events emitted. */
    public static FoodOrder rehydrate(OrderId id, CustomerId customerId, DeliveryAddress address, List<OrderLine> lines,
                                      OrderStatus status, PaymentAuthorization payment, CourierId courierId,
                                      Instant placedAt, Long version) {
        return new FoodOrder(id, customerId, address, lines, status, payment, courierId, placedAt, version,
                Clock.systemUTC());
    }

    // ------------------------------------------------------------------ behaviour

    public void recordPayment(PaymentAuthorization authorization) {
        Objects.requireNonNull(authorization);
        if (status != OrderStatus.PLACED) {
            throw new IllegalOrderStateTransitionException("Payment can only be recorded while order is PLACED");
        }
        if (authorization.status() == PaymentStatus.NOT_ATTEMPTED) {
            throw new IllegalArgumentException("A payment outcome must be AUTHORIZED or DEFERRED_PENDING");
        }
        this.payment = authorization;
    }

    /** Routes every line to a kitchen station using the given Strategy and sends the order into the kitchen. */
    public void routeToKitchen(KitchenRoutingStrategy strategy, StationLoad currentLoad) {
        Objects.requireNonNull(strategy);
        if (payment.status() == PaymentStatus.NOT_ATTEMPTED) {
            throw new IllegalOrderStateTransitionException("Order cannot enter the kitchen before payment is recorded");
        }
        OrderStatus next = status.transitionTo(OrderStatus.IN_KITCHEN);
        StationLoad runningLoad = currentLoad == null ? StationLoad.empty() : currentLoad;
        Map<KitchenStation, Integer> tickets = new EnumMap<>(KitchenStation.class);
        for (OrderLine line : lines) {
            KitchenStation station = strategy.selectStation(line.item().category(), runningLoad);
            line.assignStation(station);
            runningLoad = runningLoad.increment(station); // spread lines of the same order too
            tickets.merge(station, 1, Integer::sum);
        }
        this.status = next;
        domainEvents.add(new OrderRoutedToKitchenEvent(UUID.randomUUID(), id, total(), payment.status(), tickets, now()));
    }

    public void markLinePrepared(OrderLineId lineId) {
        if (status != OrderStatus.IN_KITCHEN) {
            throw new IllegalOrderStateTransitionException("Lines can only be prepared while order is IN_KITCHEN (is " + status + ")");
        }
        OrderLine line = lines.stream().filter(l -> l.id().equals(lineId)).findFirst()
                .orElseThrow(() -> new OrderLineNotFoundException("Order " + id + " has no line " + lineId.value()));
        line.markPrepared();
        if (lines.stream().allMatch(OrderLine::isPrepared)) {
            this.status = status.transitionTo(OrderStatus.READY_FOR_PICKUP);
            domainEvents.add(new OrderReadyForPickupEvent(UUID.randomUUID(), id, deliveryAddress, now()));
        }
    }

    public void handOverToCourier(CourierId courier) {
        Objects.requireNonNull(courier);
        this.status = status.transitionTo(OrderStatus.PICKED_UP);
        this.courierId = courier;
        domainEvents.add(new OrderPickedUpEvent(UUID.randomUUID(), id, courier, now()));
    }

    public void confirmDelivery() {
        this.status = status.transitionTo(OrderStatus.DELIVERED);
        domainEvents.add(new OrderDeliveredEvent(UUID.randomUUID(), id, now()));
    }

    public void cancel(String reason) {
        long prepared = lines.stream().filter(OrderLine::isPrepared).count();
        if (prepared > 0) {
            throw new IllegalOrderStateTransitionException(
                    "Order cannot be cancelled: kitchen already prepared " + prepared + " line(s)");
        }
        this.status = status.transitionTo(OrderStatus.CANCELLED);
        boolean refund = payment.status() == PaymentStatus.AUTHORIZED;
        domainEvents.add(new OrderCancelledEvent(UUID.randomUUID(), id,
                reason == null || reason.isBlank() ? "customer request" : reason, refund, now()));
    }

    // ------------------------------------------------------------------ derived values

    public Money subtotal() {
        var currency = lines.get(0).item().unitPrice().currency();
        return lines.stream().map(OrderLine::lineTotal).reduce(Money.zero(currency), Money::plus);
    }

    public Money deliveryFee() {
        return subtotal().isGreaterThanOrEqual(FREE_DELIVERY_THRESHOLD)
                ? Money.zero(subtotal().currency()) : DELIVERY_FEE;
    }

    public Money total() {
        return subtotal().plus(deliveryFee());
    }

    /** Returns and clears the events recorded since the last call (published by the application layer). */
    public List<DomainEvent> pullDomainEvents() {
        List<DomainEvent> copy = List.copyOf(domainEvents);
        domainEvents.clear();
        return copy;
    }

    private Instant now() {
        return (clock == null ? Clock.systemUTC() : clock).instant();
    }

    // ------------------------------------------------------------------ accessors

    public OrderId id() { return id; }
    public CustomerId customerId() { return customerId; }
    public DeliveryAddress deliveryAddress() { return deliveryAddress; }
    public List<OrderLine> lines() { return Collections.unmodifiableList(lines); }
    public OrderStatus status() { return status; }
    public PaymentAuthorization payment() { return payment; }
    public CourierId courierId() { return courierId; }
    public Instant placedAt() { return placedAt; }
    public Long version() { return version; }
}
