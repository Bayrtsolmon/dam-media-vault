package com.architecture.capstone.domain.event;

import com.architecture.capstone.domain.model.AssetId;
import com.architecture.capstone.domain.model.OwnerId;
import java.time.Instant;
import java.util.UUID;

public record AssetPublished(UUID eventId, AssetId assetId, int versionNumber, OwnerId approvedBy,
                             Instant occurredAt) implements DomainEvent {
}
