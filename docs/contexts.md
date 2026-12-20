# Strategic Domain-Driven Design: Bounded Contexts & Glossary

Domain: **Digital Asset Management (DAM) & Media Vault** — a company's single source of truth for approved
brand images, videos and documents. Teams upload files, every file is malware-scanned, a reviewer approves it,
and only published assets may be downloaded and used.

## 1. Identified Bounded Contexts

| Context | Type | Responsibility | Data ownership |
|---|---|---|---|
| **Media Vault** (this service) | **Core** | Asset lifecycle: versions, scan gate, review, publish, archive. The business rules that make the library trustworthy. | `vault_metadata_db` (PostgreSQL, private) |
| **Identity & Access** | Supporting | Users, teams, roles (who may upload, who may review). | `identity_db` |
| **Delivery / CDN** | Supporting | Serves published files, renditions and thumbnails to websites and apps. | CDN cache + rendition store |
| **Malware Scanning** | Generic | Third-party antivirus scanning of uploaded objects. Bought, not built. | Vendor-owned |
| **Object Storage** | Generic | Stores the binary bytes (S3-compatible). The vault stores only metadata + `StorageKey`. | Bucket `dam-vault-objects` |

## 2. Context Map

```mermaid
graph LR
    IAM["Identity & Access<br/>(Supporting)"] -->|"Open Host Service<br/>user/role ids (Customer-Supplier, upstream)"| Vault["Media Vault<br/>(Core)"]
    Vault -->|"Published Language:<br/>AssetPublished / AssetArchived events"| CDN["Delivery / CDN<br/>(Supporting, downstream)"]
    Vault -->|"Anti-Corruption Layer<br/>ResilientMalwareScannerAdapter"| Scan["Malware Scanning<br/>(Generic, vendor)"]
    Vault -->|"Conformist<br/>StorageKey only"| Store["Object Storage<br/>(Generic)"]
```

- **Identity → Vault (Customer-Supplier):** the vault consumes only stable ids (`OwnerId`); it never reads user tables.
- **Vault → CDN (Published Language):** CDN reacts to `AssetPublished` / `AssetArchived` events; the vault never calls the CDN.
- **Vault → Scanner (ACL):** the vendor speaks "object URL + numeric result code"; the adapter translates it into the
  domain's `ScanVerdict` (CLEAN / INFECTED / PENDING), so the vendor vocabulary never leaks into the model.
- **Vault → Storage (Conformist):** we accept the S3 key format; the domain only holds a `StorageKey`.

## 3. Ubiquitous Language Glossary

| Term | Kind | Meaning and rules |
|---|---|---|
| **Media Asset** | Aggregate root | One logical piece of content (e.g. "Winter campaign hero banner") with its history of versions. All changes go through it. |
| **Asset Version** | Entity | One uploaded file of an asset, numbered v1, v2, … within the asset. Created and rescanned only by the asset. |
| **Asset Status** | Enum (State pattern) | DRAFT → IN_REVIEW → PUBLISHED → ARCHIVED; IN_REVIEW → DRAFT on reject. ARCHIVED is terminal. |
| **Media Type** | Enum | IMAGE, VIDEO, DOCUMENT. Every version of an asset must be the same family. |
| **Content Type** | Value object | Allow-listed MIME type (png, jpeg, webp, mp4, webm, pdf). Executables and HTML are impossible to represent. |
| **File Size** | Value object | Bytes, 1 … 500 MiB per version. |
| **Checksum** | Value object | SHA-256 of the file. Same checksum = same file = rejected duplicate. |
| **Storage Key** | Value object | Path of the bytes in object storage, `assets/{assetId}/v{n}`; path traversal (`..`) rejected. |
| **Scan Verdict** | Value object | CLEAN, INFECTED (with signature) or PENDING (scanner unavailable, scan deferred). |
| **Scan gate** | Invariant | An asset can be submitted for review only if its latest version is CLEAN. |
| **Four-eyes rule** | Invariant | The owner of an asset cannot approve it; another person must. |
| **Owner / Reviewer** | Value object (`OwnerId`) | Id of a person from Identity & Access. |
| **AssetVersionUploaded, AssetSubmittedForReview, AssetPublished, AssetArchived** | Domain events | Past-tense facts published after the aggregate is saved; consumed by audit and the CDN. |
