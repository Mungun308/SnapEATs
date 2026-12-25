package com.architecture.capstone.infrastructure.messaging;

import com.architecture.capstone.domain.event.DomainEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

/** Writes every domain event to the audit log (cross-cutting concern, arc42 section 8). */
@Component
class AuditTrailListener {

    private static final Logger audit = LoggerFactory.getLogger("AUDIT");

    @Async
    @TransactionalEventListener(fallbackExecution = true)
    public void on(DomainEvent event) {
        audit.info("event={} id={} order={} at={}", event.getClass().getSimpleName(), event.eventId(),
                event.orderId(), event.occurredAt());
    }
}
