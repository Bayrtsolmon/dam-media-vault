package com.architecture.capstone.domain.event;

import com.architecture.capstone.domain.model.AssetId;
import java.time.Instant;
import java.util.UUID;

/** Something that happened to an asset, named in past tense. */
public interface DomainEvent {
    UUID eventId();
    AssetId assetId();
    Instant occurredAt();
}
