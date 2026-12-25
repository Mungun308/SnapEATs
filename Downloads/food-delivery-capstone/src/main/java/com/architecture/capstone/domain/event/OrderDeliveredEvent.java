package com.architecture.capstone.domain.event;

import com.architecture.capstone.domain.vo.OrderId;

import java.time.Instant;
import java.util.UUID;

/** Customer received the order. */
public record OrderDeliveredEvent(UUID eventId, OrderId orderId, Instant occurredAt) implements DomainEvent {
}
