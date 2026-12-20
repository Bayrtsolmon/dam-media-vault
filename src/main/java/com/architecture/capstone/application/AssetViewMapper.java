package com.architecture.capstone.application;

import com.architecture.capstone.domain.model.AssetVersion;
import com.architecture.capstone.domain.model.MediaAsset;

/** Maps the aggregate to its read model so the domain object never leaks out of the core. */
public final class AssetViewMapper {

    private AssetViewMapper() { }

    public static AssetView toView(MediaAsset a) {
        return new AssetView(a.id().toString(), a.owner().value(), a.title().value(), a.mediaType().name(),
                a.status().name(), a.tags(), a.createdAt(),
                a.versions().stream().map(AssetViewMapper::toView).toList());
    }

    public static AssetView.VersionView toView(AssetVersion v) {
        return new AssetView.VersionView(v.number(), v.contentType().mime(), v.size().bytes(),
                v.checksum().sha256(), v.storageKey().value(), v.scan().status().name(),
                v.scan().detail(), v.uploadedAt());
    }
}
