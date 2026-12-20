package com.architecture.capstone.domain.model;

/** Shared fixtures for the pure domain tests. */
final class TestData {
    static final String SHA_A = "a".repeat(64);
    static final String SHA_B = "b".repeat(64);
    static final String SHA_C = "c".repeat(64);

    private TestData() { }

    static MediaAsset imageAsset() {
        return MediaAsset.builder()
                .owner(new OwnerId("designer-07"))
                .title(new AssetTitle("Winter campaign hero banner"))
                .mediaType(MediaType.IMAGE)
                .tag("campaign").tag("winter")
                .build();
    }

    static AssetVersion uploadPng(MediaAsset a, String sha, ScanVerdict scan) {
        return a.uploadVersion(new ContentType("image/png"), FileSize.ofMegabytes(2), new Checksum(sha), scan);
    }
}
