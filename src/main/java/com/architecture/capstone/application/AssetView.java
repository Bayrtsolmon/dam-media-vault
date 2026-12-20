package com.architecture.capstone.application;

import java.time.Instant;
import java.util.List;
import java.util.Set;

/** Read model returned by the use cases; the REST adapter turns it into JSON. */
public record AssetView(String id, String ownerId, String title, String mediaType, String status,
                        Set<String> tags, Instant createdAt, List<VersionView> versions) {

    public record VersionView(int number, String contentType, long sizeBytes, String sha256,
                              String storageKey, String scanStatus, String scanDetail, Instant uploadedAt) {
    }
}
