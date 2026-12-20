package com.architecture.capstone.infrastructure.messaging;

import com.architecture.capstone.domain.event.DomainEvent;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

/**
 * Driving adapter on the async side-channel: writes an audit trail of every asset event
 * on a separate thread pool, so a slow audit sink never slows down an upload request.
 */
@Component
public class AuditTrailListener {

    private static final Logger log = LoggerFactory.getLogger(AuditTrailListener.class);
    private final List<DomainEvent> trail = new CopyOnWriteArrayList<>();

    @Async("auditExecutor")
    @EventListener
    public void on(DomainEvent event) {
        trail.add(event);
        log.info("AUDIT {} asset={} at={}", event.getClass().getSimpleName(), event.assetId(), event.occurredAt());
    }

    public List<DomainEvent> trail() {
        return List.copyOf(trail);
    }
}
