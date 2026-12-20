package com.architecture.capstone.infrastructure.messaging;

import com.architecture.capstone.domain.event.DomainEvent;
import com.architecture.capstone.domain.port.out.DomainEventPublisherPort;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

/** Driven adapter: forwards domain events to Spring's event multicaster (the async side-channel). */
@Component
public class SpringDomainEventPublisher implements DomainEventPublisherPort {

    private final ApplicationEventPublisher publisher;

    public SpringDomainEventPublisher(ApplicationEventPublisher publisher) {
        this.publisher = publisher;
    }

    @Override
    public void publish(DomainEvent event) {
        publisher.publishEvent(event);
    }
}
