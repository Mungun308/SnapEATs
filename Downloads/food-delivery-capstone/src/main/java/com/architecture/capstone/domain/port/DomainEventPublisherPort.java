package com.architecture.capstone.domain.port;

import com.architecture.capstone.domain.event.DomainEvent;

import java.util.List;

/** Outbound port for the asynchronous event side-channel. */
public interface DomainEventPublisherPort {

    void publish(List<DomainEvent> events);
}
