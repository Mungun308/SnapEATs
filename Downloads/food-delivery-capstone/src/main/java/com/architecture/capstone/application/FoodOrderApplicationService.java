package com.architecture.capstone.application;

import com.architecture.capstone.application.dto.MenuItemView;
import com.architecture.capstone.application.dto.OrderView;
import com.architecture.capstone.application.dto.PlaceOrderCommand;
import com.architecture.capstone.application.dto.StationLoadView;
import com.architecture.capstone.application.exception.OrderNotFoundException;
import com.architecture.capstone.domain.exception.InvalidOrderException;
import com.architecture.capstone.domain.model.FoodOrder;
import com.architecture.capstone.domain.port.DomainEventPublisherPort;
import com.architecture.capstone.domain.port.FoodOrderRepositoryPort;
import com.architecture.capstone.domain.port.MenuCatalogPort;
import com.architecture.capstone.domain.port.PaymentPort;
import com.architecture.capstone.domain.routing.KitchenRoutingStrategy;
import com.architecture.capstone.domain.vo.CourierId;
import com.architecture.capstone.domain.vo.CustomerId;
import com.architecture.capstone.domain.vo.DeliveryAddress;
import com.architecture.capstone.domain.vo.MenuItem;
import com.architecture.capstone.domain.vo.OrderId;
import com.architecture.capstone.domain.vo.OrderLineId;
import com.architecture.capstone.domain.vo.PaymentAuthorization;
import com.architecture.capstone.domain.vo.Quantity;
import com.architecture.capstone.domain.vo.StationLoad;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * Application service (use-case orchestrator). Contains no business rules: it loads aggregates through
 * ports, invokes domain behaviour, saves, and hands the recorded domain events to the publisher port.
 */
@Service
@Transactional
public class FoodOrderApplicationService {

    private final FoodOrderRepositoryPort orders;
    private final MenuCatalogPort menu;
    private final PaymentPort payments;
    private final DomainEventPublisherPort events;
    private final KitchenRoutingStrategy routingStrategy;

    public FoodOrderApplicationService(FoodOrderRepositoryPort orders, MenuCatalogPort menu, PaymentPort payments,
                                       DomainEventPublisherPort events, KitchenRoutingStrategy routingStrategy) {
        this.orders = orders;
        this.menu = menu;
        this.payments = payments;
        this.events = events;
        this.routingStrategy = routingStrategy;
    }

    /** Use case UC-1: customer places an order; it is paid (or deferred) and routed to kitchen stations. */
    public OrderView placeOrder(PlaceOrderCommand command) {
        var a = command.address();
        FoodOrder.Builder builder = FoodOrder.builder()
                .customer(new CustomerId(command.customerId()))
                .deliverTo(new DeliveryAddress(a.street(), a.district(), a.latitude(), a.longitude()));
        for (PlaceOrderCommand.Line line : command.lines()) {
            MenuItem item = menu.findBySku(line.sku())
                    .orElseThrow(() -> new InvalidOrderException("Unknown menu item: " + line.sku()));
            builder.addLine(item, Quantity.of(line.quantity()));
        }
        FoodOrder order = builder.build();

        PaymentAuthorization authorization = payments.authorize(order.id(), order.customerId(), order.total());
        order.recordPayment(authorization);

        StationLoad load = orders.currentStationLoad();
        order.routeToKitchen(routingStrategy, load);

        orders.save(order);
        events.publish(order.pullDomainEvents());
        return OrderViewMapper.toView(order);
    }

    @Transactional(readOnly = true)
    public OrderView getOrder(UUID orderId) {
        return OrderViewMapper.toView(load(orderId));
    }

    /** UC-2: a station cook bumps a ticket as prepared. */
    public OrderView markLinePrepared(UUID orderId, UUID lineId) {
        return mutate(orderId, order -> order.markLinePrepared(OrderLineId.of(lineId)));
    }

    /** UC-3: the assigned courier picks the bag up. */
    public OrderView handOverToCourier(UUID orderId, String courierId) {
        return mutate(orderId, order -> order.handOverToCourier(new CourierId(courierId)));
    }

    /** UC-4: courier confirms delivery to the customer. */
    public OrderView confirmDelivery(UUID orderId) {
        return mutate(orderId, FoodOrder::confirmDelivery);
    }

    /** UC-5: customer cancels before any food has been prepared. */
    public void cancelOrder(UUID orderId, String reason) {
        mutate(orderId, order -> order.cancel(reason));
    }

    @Transactional(readOnly = true)
    public StationLoadView currentStationLoad() {
        StationLoad load = orders.currentStationLoad();
        Map<String, Integer> view = new LinkedHashMap<>();
        load.queuedLines().entrySet().stream()
                .sorted(Map.Entry.comparingByKey())
                .forEach(e -> view.put(e.getKey().name(), e.getValue()));
        return new StationLoadView(routingStrategy.policy().name(), view);
    }

    @Transactional(readOnly = true)
    public List<MenuItemView> menu() {
        return menu.findAll().stream().map(OrderViewMapper::toView).toList();
    }

    private OrderView mutate(UUID orderId, Consumer<FoodOrder> action) {
        FoodOrder order = load(orderId);
        action.accept(order);
        orders.save(order);
        events.publish(order.pullDomainEvents());
        return OrderViewMapper.toView(order);
    }

    private FoodOrder load(UUID orderId) {
        return orders.findById(OrderId.of(orderId)).orElseThrow(() -> new OrderNotFoundException(orderId));
    }
}
