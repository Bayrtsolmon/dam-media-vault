package com.architecture.capstone.domain.event;

import com.architecture.capstone.domain.model.AssetId;
import com.architecture.capstone.domain.model.AssetStatus;
import java.time.Instant;
import java.util.UUID;

public record AssetArchived(UUID eventId, AssetId assetId, AssetStatus previousStatus,
                            Instant occurredAt) implements DomainEvent {
}
