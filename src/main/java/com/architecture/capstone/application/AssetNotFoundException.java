package com.architecture.capstone.application;

import com.architecture.capstone.domain.model.AssetId;

/** The requested asset does not exist. Mapped to HTTP 404. */
public class AssetNotFoundException extends RuntimeException {
    public AssetNotFoundException(AssetId id) {
        super("Asset " + id + " not found");
    }
}
