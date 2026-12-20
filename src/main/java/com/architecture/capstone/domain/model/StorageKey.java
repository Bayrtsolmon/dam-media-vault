package com.architecture.capstone.domain.model;

/** Location of the binary in object storage. The vault stores metadata only; bytes live in object storage. */
public record StorageKey(String value) {
    public StorageKey {
        if (value == null || value.isBlank() || value.contains("..")) {
            throw new IllegalArgumentException("Invalid storage key");
        }
    }

    public static StorageKey forVersion(AssetId assetId, int number) {
        return new StorageKey("assets/" + assetId + "/v" + number);
    }
}
