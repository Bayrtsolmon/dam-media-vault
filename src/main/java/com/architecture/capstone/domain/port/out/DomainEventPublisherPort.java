package com.architecture.capstone.domain.port.out;

import com.architecture.capstone.domain.event.DomainEvent;

/** Outbound port: hands domain events to the asynchronous side-channel. */
public interface DomainEventPublisherPort {
    void publish(DomainEvent event);
}
