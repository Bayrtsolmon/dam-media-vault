package com.architecture.capstone.domain.model;

import java.util.Objects;
import java.util.UUID;

/** Identity of a media asset. */
public record AssetId(UUID value) {
    public AssetId {
        Objects.requireNonNull(value, "AssetId cannot be null");
    }

    public static AssetId newId() {
        return new AssetId(UUID.randomUUID());
    }

    public static AssetId of(String text) {
        return new AssetId(UUID.fromString(text));
    }

    @Override
    public String toString() {
        return value.toString();
    }
}
