package com.architecture.capstone.domain.event;

import com.architecture.capstone.domain.vo.OrderId;

import java.time.Instant;
import java.util.UUID;

/** Order cancelled before any food was prepared; refundRequired tells Billing whether money was authorized. */
public record OrderCancelledEvent(UUID eventId, OrderId orderId, String reason, boolean refundRequired,
                                  Instant occurredAt) implements DomainEvent {
}
