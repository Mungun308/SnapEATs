package com.architecture.capstone.domain.event;

import com.architecture.capstone.domain.vo.CourierId;
import com.architecture.capstone.domain.vo.OrderId;

import java.time.Instant;
import java.util.UUID;

/** Courier physically took the bag from the pickup shelf. */
public record OrderPickedUpEvent(UUID eventId, OrderId orderId, CourierId courierId, Instant occurredAt)
        implements DomainEvent {
}
