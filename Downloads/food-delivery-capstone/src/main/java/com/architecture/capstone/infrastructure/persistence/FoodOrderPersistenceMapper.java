package com.architecture.capstone.infrastructure.persistence;

import com.architecture.capstone.domain.model.FoodOrder;
import com.architecture.capstone.domain.model.KitchenStation;
import com.architecture.capstone.domain.model.LineStatus;
import com.architecture.capstone.domain.model.MenuCategory;
import com.architecture.capstone.domain.model.OrderLine;
import com.architecture.capstone.domain.model.OrderStatus;
import com.architecture.capstone.domain.model.PaymentStatus;
import com.architecture.capstone.domain.vo.CourierId;
import com.architecture.capstone.domain.vo.CustomerId;
import com.architecture.capstone.domain.vo.DeliveryAddress;
import com.architecture.capstone.domain.vo.MenuItem;
import com.architecture.capstone.domain.vo.Money;
import com.architecture.capstone.domain.vo.OrderId;
import com.architecture.capstone.domain.vo.OrderLineId;
import com.architecture.capstone.domain.vo.PaymentAuthorization;
import com.architecture.capstone.domain.vo.Quantity;

import java.util.Currency;

/** Translates between the pure domain aggregate and the JPA persistence model (both directions). */
final class FoodOrderPersistenceMapper {

    private FoodOrderPersistenceMapper() {
    }

    static FoodOrderJpaEntity toEntity(FoodOrder order) {
        var lines = order.lines().stream().map(l -> new OrderLineEmbeddable(
                l.id().value(), l.item().sku(), l.item().name(), l.item().category().name(),
                l.item().unitPrice().amount(), l.item().unitPrice().currency().getCurrencyCode(),
                l.quantity().value(), l.station() == null ? null : l.station().name(), l.status().name()
        )).toList();
        var a = order.deliveryAddress();
        var p = order.payment();
        return new FoodOrderJpaEntity(order.id().value(), order.customerId().value(), a.street(), a.district(),
                a.latitude(), a.longitude(), order.status().name(), p.status().name(), p.reference(), p.message(),
                order.courierId() == null ? null : order.courierId().value(), order.placedAt(), order.version(), lines);
    }

    static FoodOrder toDomain(FoodOrderJpaEntity e) {
        var lines = e.getLines().stream().map(l -> OrderLine.rehydrate(
                OrderLineId.of(l.getLineId()),
                new MenuItem(l.getSku(), l.getName(), MenuCategory.valueOf(l.getCategory()),
                        new Money(l.getUnitPrice(), Currency.getInstance(l.getCurrency()))),
                Quantity.of(l.getQuantity()),
                l.getStation() == null ? null : KitchenStation.valueOf(l.getStation()),
                LineStatus.valueOf(l.getStatus())
        )).toList();
        return FoodOrder.rehydrate(
                OrderId.of(e.getId()),
                new CustomerId(e.getCustomerId()),
                new DeliveryAddress(e.getStreet(), e.getDistrict(), e.getLatitude(), e.getLongitude()),
                lines,
                OrderStatus.valueOf(e.getStatus()),
                new PaymentAuthorization(e.getPaymentReference(), PaymentStatus.valueOf(e.getPaymentStatus()),
                        e.getPaymentMessage()),
                e.getCourierId() == null ? null : new CourierId(e.getCourierId()),
                e.getPlacedAt(),
                e.getVersion());
    }
}
