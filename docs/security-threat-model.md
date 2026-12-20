# STRIDE Threat Model — DAM & Media Vault

**Assets protected:** integrity of the published library (no malware, no unapproved files), confidentiality of
unpublished drafts, availability of the upload/review flow, accountability of approvals.
**Trust boundaries:** Internet → Ingress; Ingress → Vault service; Vault → scanner vendor; client → object storage.

| STRIDE | Threat in this system | Mitigation (implemented ✔ / planned ◻) |
|---|---|---|
| **S**poofing | Caller fakes `X-User-Id` to act as a reviewer | ◻ Ingress validates OAuth2/OIDC JWT and sets the user id; service trusts only the gateway (network policy). ✔ Ids are value objects, blank ids rejected (400). |
| **T**ampering | File replaced in storage after it was scanned; path traversal in storage key | ✔ SHA-256 `Checksum` recorded per version (re-verify on download). ✔ `StorageKey` rejects `..`. ◻ Bucket object lock / versioning. |
| **R**epudiation | Reviewer denies having approved a harmful asset | ✔ `AssetPublished` event records `approvedBy` and timestamp; ✔ async `AuditTrailListener` keeps an audit trail. ◻ Append-only audit store. |
| **I**nformation disclosure | Unpublished drafts downloaded by outsiders; stack traces in errors | ✔ Only `PUBLISHED` is downloadable (`AssetStatus.isDownloadable`). ✔ Errors are ProblemDetail without stack traces. ◻ Short-lived pre-signed URLs. |
| **D**enial of service | Upload floods; slow scanner exhausts threads; huge files | ✔ Rate limiter `uploadApi` → 429. ✔ Circuit breaker on scanner. ✔ 500 MiB per version, 20 versions per asset, 10 tags. ✔ Bounded audit thread pool. |
| **E**levation of privilege | Owner approves own asset; uploading an executable disguised as media | ✔ Four-eyes rule in the aggregate (409). ✔ MIME allow-list (400). ✔ Container runs as non-root user 1001. ◻ Role check "REVIEWER" from Identity context. |

**Residual risks:** JWT validation and role checks are delegated to the gateway (not in this spike); the in-memory
store has no durability; the simulated scanner must be replaced with the vendor client before production.
