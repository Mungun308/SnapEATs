package com.architecture.capstone.application;

import com.architecture.capstone.application.dto.MenuItemView;
import com.architecture.capstone.application.dto.OrderView;
import com.architecture.capstone.domain.model.FoodOrder;
import com.architecture.capstone.domain.model.OrderLine;
import com.architecture.capstone.domain.vo.MenuItem;

/** Maps domain aggregates to application read models (keeps domain types out of the REST layer). */
final class OrderViewMapper {

    private OrderViewMapper() {
    }

    static OrderView toView(FoodOrder order) {
        return new OrderView(
                order.id().value(),
                order.customerId().value(),
                order.status().name(),
                order.payment().status().name(),
                order.payment().reference(),
                order.courierId() == null ? null : order.courierId().value(),
                order.subtotal().currency().getCurrencyCode(),
                order.subtotal().amount(),
                order.deliveryFee().amount(),
                order.total().amount(),
                order.placedAt(),
                order.lines().stream().map(OrderViewMapper::toLineView).toList());
    }

    private static OrderView.OrderLineView toLineView(OrderLine line) {
        return new OrderView.OrderLineView(
                line.id().value(),
                line.item().sku(),
                line.item().name(),
                line.item().category().name(),
                line.quantity().value(),
                line.lineTotal().amount(),
                line.station() == null ? null : line.station().name(),
                line.status().name());
    }

    static MenuItemView toView(MenuItem item) {
        return new MenuItemView(item.sku(), item.name(), item.category().name(), item.unitPrice().amount(),
                item.unitPrice().currency().getCurrencyCode(),
                item.category().capableStations().stream().map(Enum::name).toList());
    }
}
