package com.architecture.capstone.domain.event;

import com.architecture.capstone.domain.model.AssetId;
import com.architecture.capstone.domain.model.ScanStatus;
import java.time.Instant;
import java.util.UUID;

public record AssetVersionUploaded(UUID eventId, AssetId assetId, int versionNumber,
                                   ScanStatus scanStatus, Instant occurredAt) implements DomainEvent {
}
