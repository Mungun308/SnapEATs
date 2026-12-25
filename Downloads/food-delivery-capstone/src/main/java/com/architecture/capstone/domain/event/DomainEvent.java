package com.architecture.capstone.domain.event;

import com.architecture.capstone.domain.vo.OrderId;

import java.time.Instant;
import java.util.UUID;

/** Marker for facts that happened inside the FoodOrder aggregate. Published on the async side-channel. */
public sealed interface DomainEvent
        permits OrderRoutedToKitchenEvent, OrderReadyForPickupEvent, OrderPickedUpEvent,
                OrderDeliveredEvent, OrderCancelledEvent {
    UUID eventId();
    OrderId orderId();
    Instant occurredAt();
}
