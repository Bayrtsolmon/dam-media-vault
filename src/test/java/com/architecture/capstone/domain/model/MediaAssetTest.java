package com.architecture.capstone.domain.model;

import static com.architecture.capstone.domain.model.TestData.SHA_A;
import static com.architecture.capstone.domain.model.TestData.SHA_B;
import static com.architecture.capstone.domain.model.TestData.SHA_C;
import static com.architecture.capstone.domain.model.TestData.imageAsset;
import static com.architecture.capstone.domain.model.TestData.uploadPng;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.architecture.capstone.domain.event.AssetArchived;
import com.architecture.capstone.domain.event.AssetPublished;
import com.architecture.capstone.domain.event.AssetSubmittedForReview;
import com.architecture.capstone.domain.event.AssetVersionUploaded;
import com.architecture.capstone.domain.event.DomainEvent;
import java.util.List;
import org.junit.jupiter.api.Test;

class MediaAssetTest {

    private static final OwnerId REVIEWER = new OwnerId("brand-lead-02");

    @Test
    void builderCreatesDraftWithNormalisedTags() {
        MediaAsset a = imageAsset();
        assertEquals(AssetStatus.DRAFT, a.status());
        assertEquals(List.of("campaign", "winter"), List.copyOf(a.tags()));
        assertTrue(a.versions().isEmpty());
    }

    @Test
    void builderRequiresOwnerTitleAndType() {
        assertThrows(IllegalArgumentException.class, () -> MediaAsset.builder()
                .title(new AssetTitle("No owner")).mediaType(MediaType.IMAGE).build());
        assertThrows(IllegalArgumentException.class, () -> MediaAsset.builder()
                .owner(new OwnerId("o")).mediaType(MediaType.IMAGE).build());
        assertThrows(IllegalArgumentException.class, () -> MediaAsset.builder()
                .owner(new OwnerId("o")).title(new AssetTitle("No type")).build());
    }

    @Test
    void uploadNumbersVersionsAndRecordsEvent() {
        MediaAsset a = imageAsset();
        AssetVersion v1 = uploadPng(a, SHA_A, ScanVerdict.clean());
        AssetVersion v2 = uploadPng(a, SHA_B, ScanVerdict.clean());
        assertEquals(1, v1.number());
        assertEquals(2, v2.number());
        assertEquals("assets/" + a.id() + "/v2", v2.storageKey().value());
        List<DomainEvent> events = a.pullDomainEvents();
        assertEquals(2, events.size());
        assertInstanceOf(AssetVersionUploaded.class, events.get(0));
    }

    @Test
    void sameFileCannotBeUploadedTwiceAndAssetStaysUntouched() {
        MediaAsset a = imageAsset();
        uploadPng(a, SHA_A, ScanVerdict.clean());
        a.pullDomainEvents();
        assertThrows(DomainRuleViolation.class, () -> uploadPng(a, SHA_A, ScanVerdict.clean()));
        assertEquals(1, a.versions().size());
        assertTrue(a.pullDomainEvents().isEmpty());
    }

    @Test
    void versionMustMatchTheAssetMediaFamily() {
        MediaAsset a = imageAsset();
        assertThrows(DomainRuleViolation.class, () -> a.uploadVersion(new ContentType("video/mp4"),
                FileSize.ofMegabytes(10), new Checksum(SHA_A), ScanVerdict.clean()));
        assertTrue(a.versions().isEmpty());
    }

    @Test
    void atMostTwentyVersions() {
        MediaAsset a = imageAsset();
        for (int i = 0; i < MediaAsset.MAX_VERSIONS; i++) {
            uploadPng(a, String.format("%064x", i + 1), ScanVerdict.clean());
        }
        assertThrows(DomainRuleViolation.class, () -> uploadPng(a, "f".repeat(64), ScanVerdict.clean()));
        assertEquals(MediaAsset.MAX_VERSIONS, a.versions().size());
    }

    @Test
    void cannotSubmitWithoutVersions() {
        MediaAsset a = imageAsset();
        assertThrows(DomainRuleViolation.class, a::submitForReview);
        assertEquals(AssetStatus.DRAFT, a.status());
    }

    @Test
    void pendingScanBlocksReviewUntilRescanIsClean() {
        MediaAsset a = imageAsset();
        uploadPng(a, SHA_A, ScanVerdict.deferred("scanner down"));
        assertThrows(DomainRuleViolation.class, a::submitForReview);
        assertEquals(AssetStatus.DRAFT, a.status());
        a.recordScanResult(1, ScanVerdict.clean());
        a.submitForReview();
        assertEquals(AssetStatus.IN_REVIEW, a.status());
    }

    @Test
    void infectedLatestVersionBlocksReview() {
        MediaAsset a = imageAsset();
        uploadPng(a, SHA_A, ScanVerdict.clean());
        uploadPng(a, SHA_B, ScanVerdict.infected("EICAR-Test-Signature"));
        DomainRuleViolation e = assertThrows(DomainRuleViolation.class, a::submitForReview);
        assertTrue(e.getMessage().contains("infected"));
        uploadPng(a, SHA_C, ScanVerdict.clean());
        a.submitForReview();
        assertEquals(AssetStatus.IN_REVIEW, a.status());
    }

    @Test
    void noNewVersionsOnceInReview() {
        MediaAsset a = imageAsset();
        uploadPng(a, SHA_A, ScanVerdict.clean());
        a.submitForReview();
        assertThrows(DomainRuleViolation.class, () -> uploadPng(a, SHA_B, ScanVerdict.clean()));
    }

    @Test
    void fullLifecycleRecordsEventsInOrder() {
        MediaAsset a = imageAsset();
        uploadPng(a, SHA_A, ScanVerdict.clean());
        a.submitForReview();
        a.approve(REVIEWER);
        a.archive();
        assertEquals(AssetStatus.ARCHIVED, a.status());
        List<DomainEvent> ev = a.pullDomainEvents();
        assertInstanceOf(AssetVersionUploaded.class, ev.get(0));
        assertInstanceOf(AssetSubmittedForReview.class, ev.get(1));
        assertInstanceOf(AssetPublished.class, ev.get(2));
        assertInstanceOf(AssetArchived.class, ev.get(3));
        assertEquals(AssetStatus.PUBLISHED, ((AssetArchived) ev.get(3)).previousStatus());
    }

    @Test
    void ownerCannotApproveOwnAsset() {
        MediaAsset a = imageAsset();
        uploadPng(a, SHA_A, ScanVerdict.clean());
        a.submitForReview();
        assertThrows(DomainRuleViolation.class, () -> a.approve(a.owner()));
        assertEquals(AssetStatus.IN_REVIEW, a.status());
    }

    @Test
    void cannotApproveADraft() {
        MediaAsset a = imageAsset();
        assertThrows(DomainRuleViolation.class, () -> a.approve(REVIEWER));
    }

    @Test
    void rejectSendsBackToDraftAndAllowsNewVersion() {
        MediaAsset a = imageAsset();
        uploadPng(a, SHA_A, ScanVerdict.clean());
        a.submitForReview();
        a.reject();
        assertEquals(AssetStatus.DRAFT, a.status());
        uploadPng(a, SHA_B, ScanVerdict.clean());
        assertEquals(2, a.versions().size());
    }

    @Test
    void archivedIsTerminal() {
        MediaAsset a = imageAsset();
        a.archive();
        assertThrows(DomainRuleViolation.class, a::archive);
        assertThrows(DomainRuleViolation.class, a::submitForReview);
        assertThrows(DomainRuleViolation.class, () -> uploadPng(a, SHA_A, ScanVerdict.clean()));
        assertThrows(DomainRuleViolation.class, () -> a.rename(new AssetTitle("New name")));
    }

    @Test
    void onlyPublishedAssetsAreDownloadable() {
        assertTrue(AssetStatus.PUBLISHED.isDownloadable());
        assertFalse(AssetStatus.DRAFT.isDownloadable());
        assertFalse(AssetStatus.IN_REVIEW.isDownloadable());
        assertFalse(AssetStatus.ARCHIVED.isDownloadable());
    }

    @Test
    void pullDomainEventsReturnsEachEventOnce() {
        MediaAsset a = imageAsset();
        uploadPng(a, SHA_A, ScanVerdict.clean());
        assertEquals(1, a.pullDomainEvents().size());
        assertTrue(a.pullDomainEvents().isEmpty());
    }

    @Test
    void callersCannotModifyVersionList() {
        MediaAsset a = imageAsset();
        uploadPng(a, SHA_A, ScanVerdict.clean());
        assertThrows(UnsupportedOperationException.class, () -> a.versions().clear());
        assertEquals(1, a.versions().size());
    }
}
