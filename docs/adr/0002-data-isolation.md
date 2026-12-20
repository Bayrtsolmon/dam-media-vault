# ADR-0002: Private Metadata, External Bytes

## Status
Accepted

## Context
Media files are large (up to 500 MiB per version, 20 versions per asset). Storing bytes in a relational database
bloats backups and slows queries. Other contexts (Delivery/CDN, Identity) also want asset data; letting them read our
tables would couple their releases to our schema. We need integrity of the asset lifecycle and independent evolution.

## Decision
- **Database-per-context:** the Media Vault owns a private PostgreSQL schema `vault_metadata_db` for asset metadata
  (asset, versions, status, scan verdict, checksum, `revision`). No other service connects to it.
- **Bytes outside the database:** binaries live in object storage; the aggregate holds only a `StorageKey`
  (`assets/{assetId}/v{n}`) and the SHA-256 `Checksum`, which also detects duplicate uploads.
- **Integration by events and API only:** other contexts get data from `AssetPublished`/`AssetArchived` events or the
  REST API, never by SQL.
- **Spike scope:** `InMemoryAssetRepository` (thread-safe `ConcurrentHashMap`) implements `AssetRepositoryPort` for
  development and tests; the PostgreSQL adapter implements the same port with optimistic locking on `revision`.

## Consequences

### Positive Consequences
- Small, fast metadata database; backups do not include gigabytes of media.
- Other contexts can change independently; our schema is private.
- Duplicate and tampered files are detectable through the checksum.

### Operational Costs Accepted
1. **Two stores to keep consistent:** metadata can point to a missing or orphaned object (upload failed after the
   metadata was saved); we need a periodic reconciliation job between the bucket and the database.
2. **Eventual consistency for consumers:** the CDN learns about publication asynchronously, so for a short time a
   published asset may not yet be available at the edge; and the in-memory spike store loses data on restart.

## Rejected Alternatives
- **Shared database for all DAM contexts:** easy joins, but every schema change needs lockstep releases and other
  services could bypass the aggregate's rules.
- **Store bytes as BLOBs in PostgreSQL:** transactional, but huge backups, slow replication and poor streaming
  performance for 500 MiB files.
