package com.architecture.capstone.application;

import com.architecture.capstone.domain.event.DomainEvent;
import com.architecture.capstone.domain.model.AssetId;
import com.architecture.capstone.domain.model.AssetTitle;
import com.architecture.capstone.domain.model.AssetVersion;
import com.architecture.capstone.domain.model.Checksum;
import com.architecture.capstone.domain.model.ContentType;
import com.architecture.capstone.domain.model.FileSize;
import com.architecture.capstone.domain.model.MediaAsset;
import com.architecture.capstone.domain.model.MediaType;
import com.architecture.capstone.domain.model.OwnerId;
import com.architecture.capstone.domain.model.ScanStatus;
import com.architecture.capstone.domain.model.ScanVerdict;
import com.architecture.capstone.domain.model.StorageKey;
import com.architecture.capstone.domain.port.out.AssetRepositoryPort;
import com.architecture.capstone.domain.port.out.DomainEventPublisherPort;
import com.architecture.capstone.domain.port.out.MalwareScannerPort;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.function.Consumer;

/**
 * Use cases of the Media Vault. Holds no business rules: load aggregate -> run command -> save -> publish events.
 * Plain Java (no Spring annotations); wired in infrastructure.config.
 */
public class AssetApplicationService {

    private final AssetRepositoryPort repository;
    private final DomainEventPublisherPort events;
    private final MalwareScannerPort scanner;

    public AssetApplicationService(AssetRepositoryPort repository, DomainEventPublisherPort events,
                                   MalwareScannerPort scanner) {
        this.repository = Objects.requireNonNull(repository);
        this.events = Objects.requireNonNull(events);
        this.scanner = Objects.requireNonNull(scanner);
    }

    public AssetView createAsset(CreateAssetCommand cmd) {
        MediaAsset.Builder builder = MediaAsset.builder()
                .owner(new OwnerId(cmd.ownerId()))
                .title(new AssetTitle(cmd.title()))
                .mediaType(parseMediaType(cmd.mediaType()));
        cmd.tags().forEach(builder::tag);
        MediaAsset asset = builder.build();
        repository.save(asset);
        return AssetViewMapper.toView(asset);
    }

    /** Scans the file through the (resilient) scanner port, then lets the aggregate decide. */
    public AssetView.VersionView uploadVersion(AssetId id, UploadVersionCommand cmd) {
        ContentType type = new ContentType(cmd.contentType());
        FileSize size = new FileSize(cmd.sizeBytes());
        Checksum checksum = new Checksum(cmd.sha256());
        MediaAsset asset = load(id);
        synchronized (asset) {         // one command at a time per aggregate
            StorageKey key = StorageKey.forVersion(id, asset.versions().size() + 1);
            ScanVerdict verdict = scanner.scan(key, checksum, size);
            AssetVersion version = asset.uploadVersion(type, size, checksum, verdict);
            saveAndPublish(asset);
            return AssetViewMapper.toView(version);
        }
    }

    /** Re-runs scans that were deferred while the scanner was unavailable. */
    public AssetView rescanPending(AssetId id) {
        return execute(id, asset -> asset.versions().stream()
                .filter(v -> v.scan().status() == ScanStatus.PENDING)
                .forEach(v -> asset.recordScanResult(v.number(),
                        scanner.scan(v.storageKey(), v.checksum(), v.size()))));
    }

    public AssetView submitForReview(AssetId id) {
        return execute(id, MediaAsset::submitForReview);
    }

    public AssetView approve(AssetId id, OwnerId reviewer) {
        return execute(id, asset -> asset.approve(reviewer));
    }

    public AssetView reject(AssetId id) {
        return execute(id, MediaAsset::reject);
    }

    public void archive(AssetId id) {
        execute(id, MediaAsset::archive);
    }

    public AssetView get(AssetId id) {
        return AssetViewMapper.toView(load(id));
    }

    public List<AssetView> listByOwner(OwnerId owner) {
        return repository.findByOwner(owner).stream().map(AssetViewMapper::toView).toList();
    }

    // ------------------------------------------------------------------

    private AssetView execute(AssetId id, Consumer<MediaAsset> command) {
        MediaAsset asset = load(id);
        synchronized (asset) {         // one command at a time per aggregate
            command.accept(asset);      // throws -> nothing saved, nothing published
            saveAndPublish(asset);
            return AssetViewMapper.toView(asset);
        }
    }

    private void saveAndPublish(MediaAsset asset) {
        repository.save(asset);
        for (DomainEvent e : asset.pullDomainEvents()) {
            events.publish(e);           // only after a successful save
        }
    }

    private MediaAsset load(AssetId id) {
        return repository.findById(id).orElseThrow(() -> new AssetNotFoundException(id));
    }

    private static MediaType parseMediaType(String text) {
        if (text == null) {
            throw new IllegalArgumentException("Media type is required");
        }
        try {
            return MediaType.valueOf(text.strip().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Unknown media type: " + text);
        }
    }
}
