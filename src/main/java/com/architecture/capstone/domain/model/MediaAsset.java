package com.architecture.capstone.domain.model;

import com.architecture.capstone.domain.event.AssetArchived;
import com.architecture.capstone.domain.event.AssetPublished;
import com.architecture.capstone.domain.event.AssetSubmittedForReview;
import com.architecture.capstone.domain.event.AssetVersionUploaded;
import com.architecture.capstone.domain.event.DomainEvent;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Aggregate root of the Media Vault context. All changes to versions and status go through it.
 *
 * Invariants:
 *  1. New versions only while DRAFT.
 *  2. Every version has the asset's media family (an image asset never gets a video version).
 *  3. The same file (same checksum) cannot be uploaded twice.
 *  4. At most 20 versions per asset.
 *  5. Submit for review only when the latest version is scanned CLEAN.
 *  6. Four-eyes rule: the owner cannot approve their own asset.
 *  7. ARCHIVED is terminal.
 * Every command checks first and changes state only after all checks pass.
 */
public final class MediaAsset {

    public static final int MAX_VERSIONS = 20;

    private final AssetId id;
    private final OwnerId owner;
    private final MediaType mediaType;
    private final Set<String> tags;
    private final Instant createdAt;
    private AssetTitle title;
    private AssetStatus status = AssetStatus.DRAFT;
    private final List<AssetVersion> versions = new ArrayList<>();
    private final List<DomainEvent> pendingEvents = new ArrayList<>();
    private long revision;

    private MediaAsset(Builder b) {
        this.id = b.id;
        this.owner = b.owner;
        this.title = b.title;
        this.mediaType = b.mediaType;
        this.tags = Collections.unmodifiableSet(new LinkedHashSet<>(b.tags));
        this.createdAt = b.createdAt;
    }

    /** GoF BUILDER pattern (creational): many optional parts, one validated construction point. */
    public static Builder builder() {
        return new Builder();
    }

    // ------------------------------------------------------------------ commands

    public AssetVersion uploadVersion(ContentType contentType, FileSize size, Checksum checksum, ScanVerdict scan) {
        Objects.requireNonNull(contentType, "contentType");
        Objects.requireNonNull(size, "size");
        Objects.requireNonNull(checksum, "checksum");
        Objects.requireNonNull(scan, "scan");
        if (!status.acceptsNewVersions()) {
            throw new DomainRuleViolation("New versions are only accepted while the asset is DRAFT (now " + status + ")");
        }
        if (contentType.mediaType() != mediaType) {
            throw new DomainRuleViolation("A " + mediaType + " asset cannot hold a " + contentType.mime() + " file");
        }
        if (versions.stream().anyMatch(v -> v.checksum().equals(checksum))) {
            throw new DomainRuleViolation("This file was already uploaded as a version of the asset");
        }
        if (versions.size() >= MAX_VERSIONS) {
            throw new DomainRuleViolation("An asset can hold at most " + MAX_VERSIONS + " versions");
        }
        int number = versions.size() + 1;
        AssetVersion version = new AssetVersion(number, contentType, size, checksum,
                StorageKey.forVersion(id, number), scan, Instant.now());
        versions.add(version);
        record(new AssetVersionUploaded(UUID.randomUUID(), id, number, scan.status(), Instant.now()));
        return version;
    }

    /** A deferred scan finished later (scanner was down at upload time). */
    public void recordScanResult(int versionNumber, ScanVerdict verdict) {
        Objects.requireNonNull(verdict, "verdict");
        if (status == AssetStatus.ARCHIVED) {
            throw new DomainRuleViolation("Archived assets are not rescanned");
        }
        AssetVersion version = findVersion(versionNumber)
                .orElseThrow(() -> new DomainRuleViolation("No version " + versionNumber));
        version.recordScan(verdict);
        revision++;
    }

    public void submitForReview() {
        AssetVersion latest = latestVersion()
                .orElseThrow(() -> new DomainRuleViolation("Upload at least one version before review"));
        switch (latest.scan().status()) {
            case PENDING -> throw new DomainRuleViolation("Malware scan of version " + latest.number() + " is still pending");
            case INFECTED -> throw new DomainRuleViolation("Version " + latest.number() + " is infected: " + latest.scan().detail());
            case CLEAN -> { }
        }
        AssetStatus next = status.submit();
        status = next;
        record(new AssetSubmittedForReview(UUID.randomUUID(), id, latest.number(), Instant.now()));
    }

    public void approve(OwnerId reviewer) {
        Objects.requireNonNull(reviewer, "reviewer");
        if (reviewer.equals(owner)) {
            throw new DomainRuleViolation("Four-eyes rule: the owner cannot approve their own asset");
        }
        AssetStatus next = status.approve();
        status = next;
        record(new AssetPublished(UUID.randomUUID(), id, latestVersion().map(AssetVersion::number).orElse(0),
                reviewer, Instant.now()));
    }

    public void reject() {
        status = status.reject();
        revision++;
    }

    public void archive() {
        AssetStatus previous = status;
        status = status.archive();
        record(new AssetArchived(UUID.randomUUID(), id, previous, Instant.now()));
    }

    public void rename(AssetTitle newTitle) {
        Objects.requireNonNull(newTitle, "title");
        if (status == AssetStatus.ARCHIVED) {
            throw new DomainRuleViolation("Archived assets cannot be renamed");
        }
        this.title = newTitle;
        revision++;
    }

    /** Returns recorded events once; the application layer publishes them after saving. */
    public List<DomainEvent> pullDomainEvents() {
        List<DomainEvent> out = List.copyOf(pendingEvents);
        pendingEvents.clear();
        return out;
    }

    // ------------------------------------------------------------------ queries

    public Optional<AssetVersion> latestVersion() {
        return versions.isEmpty() ? Optional.empty() : Optional.of(versions.get(versions.size() - 1));
    }

    public Optional<AssetVersion> findVersion(int number) {
        return versions.stream().filter(v -> v.number() == number).findFirst();
    }

    public AssetId id() { return id; }
    public OwnerId owner() { return owner; }
    public AssetTitle title() { return title; }
    public MediaType mediaType() { return mediaType; }
    public Set<String> tags() { return tags; }
    public Instant createdAt() { return createdAt; }
    public AssetStatus status() { return status; }
    public List<AssetVersion> versions() { return List.copyOf(versions); }
    public long revision() { return revision; }

    private void record(DomainEvent event) {
        pendingEvents.add(event);
        revision++;
    }

    // ------------------------------------------------------------------ builder

    public static final class Builder {
        private AssetId id = AssetId.newId();
        private OwnerId owner;
        private AssetTitle title;
        private MediaType mediaType;
        private final Set<String> tags = new LinkedHashSet<>();
        private Instant createdAt = Instant.now();

        private Builder() { }

        public Builder id(AssetId id) { this.id = Objects.requireNonNull(id); return this; }
        public Builder owner(OwnerId owner) { this.owner = owner; return this; }
        public Builder title(AssetTitle title) { this.title = title; return this; }
        public Builder mediaType(MediaType mediaType) { this.mediaType = mediaType; return this; }
        public Builder createdAt(Instant createdAt) { this.createdAt = Objects.requireNonNull(createdAt); return this; }

        public Builder tag(String tag) {
            if (tag == null || tag.isBlank() || tag.length() > 30) {
                throw new IllegalArgumentException("Tag must be 1..30 characters");
            }
            if (tags.size() >= 10) {
                throw new IllegalArgumentException("At most 10 tags per asset");
            }
            tags.add(tag.strip().toLowerCase());
            return this;
        }

        public MediaAsset build() {
            if (owner == null) throw new IllegalArgumentException("Owner is required");
            if (title == null) throw new IllegalArgumentException("Title is required");
            if (mediaType == null) throw new IllegalArgumentException("Media type is required");
            return new MediaAsset(this);
        }
    }
}
