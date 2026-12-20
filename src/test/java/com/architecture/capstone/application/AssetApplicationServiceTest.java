package com.architecture.capstone.application;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.architecture.capstone.domain.event.AssetPublished;
import com.architecture.capstone.domain.event.DomainEvent;
import com.architecture.capstone.domain.model.AssetId;
import com.architecture.capstone.domain.model.DomainRuleViolation;
import com.architecture.capstone.domain.model.MediaAsset;
import com.architecture.capstone.domain.model.OwnerId;
import com.architecture.capstone.domain.model.ScanVerdict;
import com.architecture.capstone.domain.port.out.AssetRepositoryPort;
import com.architecture.capstone.domain.port.out.DomainEventPublisherPort;
import com.architecture.capstone.domain.port.out.MalwareScannerPort;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Use cases tested with hand-written fakes for the ports: no Spring, no database. */
class AssetApplicationServiceTest {

    static class FakeRepo implements AssetRepositoryPort {
        final Map<AssetId, MediaAsset> store = new HashMap<>();
        int saves;
        public void save(MediaAsset a) { store.put(a.id(), a); saves++; }
        public Optional<MediaAsset> findById(AssetId id) { return Optional.ofNullable(store.get(id)); }
        public List<MediaAsset> findByOwner(OwnerId o) {
            return store.values().stream().filter(a -> a.owner().equals(o)).toList();
        }
    }

    static class FakeScanner implements MalwareScannerPort {
        ScanVerdict next = ScanVerdict.clean();
        int calls;
        public ScanVerdict scan(com.architecture.capstone.domain.model.StorageKey k,
                                com.architecture.capstone.domain.model.Checksum c,
                                com.architecture.capstone.domain.model.FileSize s) {
            calls++;
            return next;
        }
    }

    FakeRepo repo;
    FakeScanner scanner;
    List<DomainEvent> published;
    AssetApplicationService service;

    @BeforeEach
    void setUp() {
        repo = new FakeRepo();
        scanner = new FakeScanner();
        published = new ArrayList<>();
        DomainEventPublisherPort events = published::add;
        service = new AssetApplicationService(repo, events, scanner);
    }

    private AssetId createImage() {
        return AssetId.of(service.createAsset(new CreateAssetCommand("designer-07", "Hero banner", "image",
                List.of("campaign"))).id());
    }

    private UploadVersionCommand png(char c) {
        return new UploadVersionCommand("image/png", 1_048_576, String.valueOf(c).repeat(64));
    }

    @Test
    void createReturnsDraftView() {
        AssetView v = service.createAsset(new CreateAssetCommand("designer-07", "Hero banner", "IMAGE", null));
        assertEquals("DRAFT", v.status());
        assertEquals("IMAGE", v.mediaType());
    }

    @Test
    void unknownMediaTypeIsRejected() {
        assertThrows(IllegalArgumentException.class, () ->
                service.createAsset(new CreateAssetCommand("o", "Title", "hologram", null)));
    }

    @Test
    void uploadScansThenStoresAndPublishesAfterSave() {
        AssetId id = createImage();
        AssetView.VersionView v = service.uploadVersion(id, png('a'));
        assertEquals(1, v.number());
        assertEquals("CLEAN", v.scanStatus());
        assertEquals(1, scanner.calls);
        assertEquals(1, published.size());
    }

    @Test
    void fullReviewFlowPublishesEvents() {
        AssetId id = createImage();
        service.uploadVersion(id, png('a'));
        service.submitForReview(id);
        AssetView v = service.approve(id, new OwnerId("brand-lead-02"));
        assertEquals("PUBLISHED", v.status());
        assertTrue(published.get(published.size() - 1) instanceof AssetPublished);
    }

    @Test
    void rejectedCommandSavesNothingAndPublishesNothing() {
        AssetId id = createImage();
        int savesBefore = repo.saves;
        assertThrows(DomainRuleViolation.class, () -> service.submitForReview(id));
        assertEquals(savesBefore, repo.saves);
        assertTrue(published.isEmpty());
    }

    @Test
    void scannerOutageDefersScanAndRescanUnblocksReview() {
        AssetId id = createImage();
        scanner.next = ScanVerdict.deferred("breaker open");
        assertEquals("PENDING", service.uploadVersion(id, png('a')).scanStatus());
        assertThrows(DomainRuleViolation.class, () -> service.submitForReview(id));
        scanner.next = ScanVerdict.clean();
        service.rescanPending(id);
        assertEquals("IN_REVIEW", service.submitForReview(id).status());
    }

    @Test
    void unknownAssetIsReported() {
        assertThrows(AssetNotFoundException.class, () -> service.get(AssetId.newId()));
    }

    @Test
    void listByOwnerReturnsOnlyThatOwnersAssets() {
        createImage();
        service.createAsset(new CreateAssetCommand("someone-else", "Other asset", "VIDEO", null));
        assertEquals(1, service.listByOwner(new OwnerId("designer-07")).size());
    }
}
