package com.architecture.capstone.domain.event;

import com.architecture.capstone.domain.vo.DeliveryAddress;
import com.architecture.capstone.domain.vo.OrderId;

import java.time.Instant;
import java.util.UUID;

/** All lines prepared. Courier Dispatch reacts by assigning the nearest courier. */
public record OrderReadyForPickupEvent(UUID eventId, OrderId orderId, DeliveryAddress deliveryAddress,
                                       Instant occurredAt) implements DomainEvent {
}
