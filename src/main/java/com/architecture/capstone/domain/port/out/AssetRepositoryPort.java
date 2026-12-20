package com.architecture.capstone.domain.port.out;

import com.architecture.capstone.domain.model.AssetId;
import com.architecture.capstone.domain.model.MediaAsset;
import com.architecture.capstone.domain.model.OwnerId;
import java.util.List;
import java.util.Optional;

/** Outbound port: where MediaAsset aggregates are stored. Implemented by a persistence adapter. */
public interface AssetRepositoryPort {
    void save(MediaAsset asset);
    Optional<MediaAsset> findById(AssetId id);
    List<MediaAsset> findByOwner(OwnerId owner);
}
