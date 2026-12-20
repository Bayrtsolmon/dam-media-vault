package com.architecture.capstone.infrastructure.persistence;

import com.architecture.capstone.domain.model.AssetId;
import com.architecture.capstone.domain.model.MediaAsset;
import com.architecture.capstone.domain.model.OwnerId;
import com.architecture.capstone.domain.port.out.AssetRepositoryPort;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Repository;

/**
 * Driven adapter for the repository port. Thread-safe in-memory store used for the spike and the tests.
 * A PostgreSQL adapter for the private vault_metadata_db implements the same port (ADR-0002);
 * swapping it changes no domain or use-case code.
 */
@Repository
public class InMemoryAssetRepository implements AssetRepositoryPort {

    private final Map<AssetId, MediaAsset> store = new ConcurrentHashMap<>();

    @Override
    public void save(MediaAsset asset) {
        store.put(asset.id(), asset);
    }

    @Override
    public Optional<MediaAsset> findById(AssetId id) {
        return Optional.ofNullable(store.get(id));
    }

    @Override
    public List<MediaAsset> findByOwner(OwnerId owner) {
        return store.values().stream()
                .filter(a -> a.owner().equals(owner))
                .sorted(Comparator.comparing(MediaAsset::createdAt))
                .toList();
    }
}
