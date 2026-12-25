package com.architecture.capstone.domain;

import com.architecture.capstone.domain.event.DomainEvent;
import com.architecture.capstone.domain.event.OrderCancelledEvent;
import com.architecture.capstone.domain.event.OrderReadyForPickupEvent;
import com.architecture.capstone.domain.event.OrderRoutedToKitchenEvent;
import com.architecture.capstone.domain.exception.IllegalOrderStateTransitionException;
import com.architecture.capstone.domain.exception.InvalidOrderException;
import com.architecture.capstone.domain.exception.OrderLineNotFoundException;
import com.architecture.capstone.domain.model.FoodOrder;
import com.architecture.capstone.domain.model.KitchenStation;
import com.architecture.capstone.domain.model.MenuCategory;
import com.architecture.capstone.domain.model.OrderStatus;
import com.architecture.capstone.domain.model.PaymentStatus;
import com.architecture.capstone.domain.routing.LoadBalancedRoutingStrategy;
import com.architecture.capstone.domain.vo.CourierId;
import com.architecture.capstone.domain.vo.CustomerId;
import com.architecture.capstone.domain.vo.DeliveryAddress;
import com.architecture.capstone.domain.vo.MenuItem;
import com.architecture.capstone.domain.vo.Money;
import com.architecture.capstone.domain.vo.OrderLineId;
import com.architecture.capstone.domain.vo.PaymentAuthorization;
import com.architecture.capstone.domain.vo.Quantity;
import com.architecture.capstone.domain.vo.StationLoad;
import org.junit.jupiter.api.Test;

import java.util.Currency;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Pure domain unit tests: no Spring context, run in milliseconds. */
class FoodOrderTest {

    static final MenuItem BURGER = new MenuItem("BRG-001", "Burger", MenuCategory.BURGER, Money.mnt(18_500));
    static final MenuItem SKEWER = new MenuItem("GRL-010", "Skewer", MenuCategory.GRILLED_MEAT, Money.mnt(24_000));
    static final MenuItem FRIES = new MenuItem("FRY-031", "Fries", MenuCategory.FRIED_SIDE, Money.mnt(6_500));
    static final MenuItem TEA = new MenuItem("DRK-060", "Tea", MenuCategory.DRINK, Money.mnt(3_500));
    static final DeliveryAddress ADDRESS = new DeliveryAddress("Peace Ave 17", "Sukhbaatar", 47.918, 106.917);
    static final PaymentAuthorization AUTHORIZED = new PaymentAuthorization("TXN-1", PaymentStatus.AUTHORIZED, "ok");

    private FoodOrder.Builder validBuilder() {
        return FoodOrder.builder().customer(new CustomerId("cust-1")).deliverTo(ADDRESS)
                .addLine(BURGER, Quantity.of(1)).addLine(FRIES, Quantity.of(1));
    }

    private FoodOrder orderInKitchen() {
        FoodOrder order = validBuilder().build();
        order.recordPayment(AUTHORIZED);
        order.routeToKitchen(new LoadBalancedRoutingStrategy(), StationLoad.empty());
        order.pullDomainEvents();
        return order;
    }

    // ---------------------------------------------------------------- creation invariants

    @Test
    void builder_creates_placed_order_with_totals() {
        FoodOrder order = validBuilder().build();
        assertThat(order.status()).isEqualTo(OrderStatus.PLACED);
        assertThat(order.subtotal()).isEqualTo(Money.mnt(25_000));
        assertThat(order.deliveryFee()).isEqualTo(Money.mnt(3_000));
        assertThat(order.total()).isEqualTo(Money.mnt(28_000));
    }

    @Test
    void delivery_is_free_from_50000_mnt() {
        FoodOrder order = validBuilder().addLine(SKEWER, Quantity.of(1)).build(); // 49,000
        assertThat(order.deliveryFee()).isEqualTo(Money.mnt(3_000));
        FoodOrder big = validBuilder().addLine(SKEWER, Quantity.of(1)).addLine(TEA, Quantity.of(1)).build(); // 52,500
        assertThat(big.deliveryFee()).isEqualTo(Money.mnt(0));
    }

    @Test
    void rejects_order_below_minimum_basket() {
        var builder = FoodOrder.builder().customer(new CustomerId("c")).deliverTo(ADDRESS).addLine(TEA, Quantity.of(2));
        assertThatThrownBy(builder::build).isInstanceOf(InvalidOrderException.class).hasMessageContaining("Minimum");
    }

    @Test
    void rejects_empty_order_and_missing_address() {
        assertThatThrownBy(() -> FoodOrder.builder().customer(new CustomerId("c")).deliverTo(ADDRESS).build())
                .isInstanceOf(InvalidOrderException.class);
        assertThatThrownBy(() -> FoodOrder.builder().customer(new CustomerId("c")).addLine(BURGER, Quantity.of(1)).build())
                .isInstanceOf(InvalidOrderException.class);
    }

    @Test
    void rejects_more_than_twenty_lines() {
        var builder = FoodOrder.builder().customer(new CustomerId("c")).deliverTo(ADDRESS);
        for (int i = 0; i < 21; i++) builder.addLine(TEA, Quantity.of(1));
        assertThatThrownBy(builder::build).isInstanceOf(InvalidOrderException.class);
    }

    @Test
    void rejects_mixed_currencies() {
        var usdItem = new MenuItem("X", "Imported", MenuCategory.DRINK, Money.of("50", Currency.getInstance("USD")));
        assertThatThrownBy(() -> validBuilder().addLine(usdItem, Quantity.of(1)).build())
                .isInstanceOf(InvalidOrderException.class);
    }

    // ---------------------------------------------------------------- routing

    @Test
    void cannot_enter_kitchen_without_payment() {
        FoodOrder order = validBuilder().build();
        assertThatThrownBy(() -> order.routeToKitchen(new LoadBalancedRoutingStrategy(), StationLoad.empty()))
                .isInstanceOf(IllegalOrderStateTransitionException.class);
    }

    @Test
    void routing_assigns_every_line_a_station_and_emits_event() {
        FoodOrder order = validBuilder().build();
        order.recordPayment(AUTHORIZED);
        order.routeToKitchen(new LoadBalancedRoutingStrategy(), StationLoad.empty());

        assertThat(order.status()).isEqualTo(OrderStatus.IN_KITCHEN);
        assertThat(order.lines()).extracting(l -> l.station())
                .containsExactly(KitchenStation.GRILL, KitchenStation.FRYER);
        List<DomainEvent> events = order.pullDomainEvents();
        assertThat(events).singleElement().isInstanceOf(OrderRoutedToKitchenEvent.class);
        assertThat(order.pullDomainEvents()).isEmpty(); // events are drained exactly once
    }

    @Test
    void lines_of_same_order_are_spread_across_capable_stations() {
        FoodOrder order = FoodOrder.builder().customer(new CustomerId("c")).deliverTo(ADDRESS)
                .addLine(SKEWER, Quantity.of(1)).addLine(SKEWER, Quantity.of(1)).build();
        order.recordPayment(AUTHORIZED);
        order.routeToKitchen(new LoadBalancedRoutingStrategy(), StationLoad.empty());
        assertThat(order.lines()).extracting(l -> l.station())
                .containsExactly(KitchenStation.GRILL, KitchenStation.WOK);
    }

    // ---------------------------------------------------------------- preparation

    @Test
    void order_becomes_ready_only_when_all_lines_prepared() {
        FoodOrder order = orderInKitchen();
        order.markLinePrepared(order.lines().get(0).id());
        assertThat(order.status()).isEqualTo(OrderStatus.IN_KITCHEN);
        assertThat(order.pullDomainEvents()).isEmpty();

        order.markLinePrepared(order.lines().get(1).id());
        assertThat(order.status()).isEqualTo(OrderStatus.READY_FOR_PICKUP);
        assertThat(order.pullDomainEvents()).singleElement().isInstanceOf(OrderReadyForPickupEvent.class);
    }

    @Test
    void preparing_same_line_twice_is_a_conflict() {
        FoodOrder order = orderInKitchen();
        OrderLineId first = order.lines().get(0).id();
        order.markLinePrepared(first);
        assertThatThrownBy(() -> order.markLinePrepared(first)).isInstanceOf(IllegalOrderStateTransitionException.class);
    }

    @Test
    void unknown_line_is_reported() {
        FoodOrder order = orderInKitchen();
        assertThatThrownBy(() -> order.markLinePrepared(OrderLineId.of(UUID.randomUUID())))
                .isInstanceOf(OrderLineNotFoundException.class);
    }

    @Test
    void full_lifecycle_to_delivered() {
        FoodOrder order = orderInKitchen();
        order.lines().forEach(l -> order.markLinePrepared(l.id()));
        order.handOverToCourier(new CourierId("courier-7"));
        order.confirmDelivery();
        assertThat(order.status()).isEqualTo(OrderStatus.DELIVERED);
        assertThat(order.courierId().value()).isEqualTo("courier-7");
    }

    @Test
    void courier_cannot_pick_up_before_food_is_ready() {
        FoodOrder order = orderInKitchen();
        assertThatThrownBy(() -> order.handOverToCourier(new CourierId("c-1")))
                .isInstanceOf(IllegalOrderStateTransitionException.class);
    }

    // ---------------------------------------------------------------- cancellation

    @Test
    void cancel_before_cooking_emits_refund_event() {
        FoodOrder order = orderInKitchen();
        order.cancel("changed my mind");
        assertThat(order.status()).isEqualTo(OrderStatus.CANCELLED);
        assertThat(order.pullDomainEvents()).singleElement()
                .isInstanceOfSatisfying(OrderCancelledEvent.class, e -> assertThat(e.refundRequired()).isTrue());
    }

    @Test
    void cannot_cancel_after_kitchen_prepared_food() {
        FoodOrder order = orderInKitchen();
        order.markLinePrepared(order.lines().get(0).id());
        assertThatThrownBy(() -> order.cancel("too late"))
                .isInstanceOf(IllegalOrderStateTransitionException.class)
                .hasMessageContaining("already prepared");
    }
}
