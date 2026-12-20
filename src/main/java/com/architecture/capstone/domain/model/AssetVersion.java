package com.architecture.capstone.domain.model;

import java.time.Instant;
import java.util.Objects;

/**
 * Entity inside the MediaAsset aggregate. Identity = version number within its asset.
 * Only the aggregate can create it or change its scan result (package-private).
 */
public final class AssetVersion {

    private final int number;
    private final ContentType contentType;
    private final FileSize size;
    private final Checksum checksum;
    private final StorageKey storageKey;
    private final Instant uploadedAt;
    private ScanVerdict scan;

    AssetVersion(int number, ContentType contentType, FileSize size, Checksum checksum,
                 StorageKey storageKey, ScanVerdict scan, Instant uploadedAt) {
        this.number = number;
        this.contentType = Objects.requireNonNull(contentType);
        this.size = Objects.requireNonNull(size);
        this.checksum = Objects.requireNonNull(checksum);
        this.storageKey = Objects.requireNonNull(storageKey);
        this.scan = Objects.requireNonNull(scan);
        this.uploadedAt = Objects.requireNonNull(uploadedAt);
    }

    void recordScan(ScanVerdict verdict) {
        this.scan = Objects.requireNonNull(verdict);
    }

    public int number() { return number; }
    public ContentType contentType() { return contentType; }
    public FileSize size() { return size; }
    public Checksum checksum() { return checksum; }
    public StorageKey storageKey() { return storageKey; }
    public ScanVerdict scan() { return scan; }
    public Instant uploadedAt() { return uploadedAt; }

    @Override
    public boolean equals(Object o) {
        return o instanceof AssetVersion v && v.number == number;
    }

    @Override
    public int hashCode() {
        return Integer.hashCode(number);
    }
}
