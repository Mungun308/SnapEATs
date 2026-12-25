package com.architecture.capstone.domain.event;

import com.architecture.capstone.domain.model.KitchenStation;
import com.architecture.capstone.domain.model.PaymentStatus;
import com.architecture.capstone.domain.vo.Money;
import com.architecture.capstone.domain.vo.OrderId;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

/** Order accepted and every line ticketed to a kitchen station. Consumed by the Kitchen Display System. */
public record OrderRoutedToKitchenEvent(UUID eventId, OrderId orderId, Money total, PaymentStatus paymentStatus,
                                        Map<KitchenStation, Integer> ticketsPerStation, Instant occurredAt)
        implements DomainEvent {
    public OrderRoutedToKitchenEvent {
        ticketsPerStation = Map.copyOf(ticketsPerStation);
    }
}
