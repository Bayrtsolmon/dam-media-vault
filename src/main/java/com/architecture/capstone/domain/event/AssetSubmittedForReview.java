package com.architecture.capstone.domain.event;

import com.architecture.capstone.domain.model.AssetId;
import java.time.Instant;
import java.util.UUID;

public record AssetSubmittedForReview(UUID eventId, AssetId assetId, int versionNumber,
                                      Instant occurredAt) implements DomainEvent {
}
