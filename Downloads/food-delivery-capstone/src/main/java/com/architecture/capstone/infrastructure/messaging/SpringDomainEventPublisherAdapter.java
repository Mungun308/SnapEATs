package com.architecture.capstone.infrastructure.messaging;

import com.architecture.capstone.domain.event.DomainEvent;
import com.architecture.capstone.domain.port.DomainEventPublisherPort;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Adapter for the async side-channel. Uses Spring's in-process multicaster today; listeners only run
 * AFTER the database transaction commits, so no event announces a state that was rolled back.
 * Replacing this class with a Kafka/RabbitMQ publisher would not touch domain or application code.
 */
@Component
class SpringDomainEventPublisherAdapter implements DomainEventPublisherPort {

    private final ApplicationEventPublisher publisher;

    SpringDomainEventPublisherAdapter(ApplicationEventPublisher publisher) {
        this.publisher = publisher;
    }

    @Override
    public void publish(List<DomainEvent> events) {
        events.forEach(publisher::publishEvent);
    }
}
