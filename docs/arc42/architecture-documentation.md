# arc42 Architecture Documentation: Digital Asset Management & Media Vault

> **Course:** ICSI304 — Software Architecture & Design (Winter 2026/2027)
> **Author / Student Name:** Ts. Bayrtsolmon (Ц. Баярцолмон)
> **Student ID:** [your SiSi ID]
> **Assigned Domain:** Digital Asset Management (DAM) & Media Vault

---

## 1. Introduction and Goals

### 1.1 Requirements Overview
- **Core business goal:** give the company one trusted library of brand media. Every file is versioned,
  malware-scanned and approved by a second person before anyone can download and publish it.
- **Primary use cases:**
  1. *A content creator creates an asset and uploads versions (v1, v2, …).*
  2. *Each version is scanned for malware; only a CLEAN latest version can go to review.*
  3. *A reviewer (not the owner) approves the asset; it becomes PUBLISHED and the CDN is notified.*
  4. *An outdated asset is archived; its history is kept for audit.*

### 1.2 Quality Goals
| Priority | Quality Attribute (ISO 25010) | Target Metric / Motivation |
|:---:|---|---|
| **1** | **Reliability – Fault tolerance** | When the malware scanner is down, uploads still answer in < 50 ms with scan PENDING; no unscanned file can be published. |
| **2** | **Security – Integrity** | 100% of published versions are CLEAN and approved by someone other than the owner. |
| **3** | **Maintainability – Modifiability** | Domain rules have zero framework imports (ArchUnit); swapping storage or scanner vendor touches one adapter. |

### 1.3 Stakeholders
| Role | Expectation |
|---|---|
| Content creators | Fast uploads, clear reason when a file is refused |
| Brand reviewers | Only scanned files reach review; full version history |
| Security officer | No malware and no self-approval in the published library |
| Operations | Health endpoints, bounded resources, predictable failure modes |

---

## 3. Context and Scope

### 3.1 Business Context
```mermaid
graph TD
    Creator["Content Creator"] -->|"Create asset, upload versions"| System["DAM & Media Vault"]
    Reviewer["Brand Reviewer"] -->|"Submit / approve / reject"| System
    System -->|"Scan each new file"| Scanner["Malware Scanning vendor"]
    System -->|"AssetPublished / AssetArchived"| CDN["CDN / Delivery"]
    System -->|"Validates user ids"| IAM["Identity Provider"]
```

### 3.2 Technical Context
| Neighbour | Channel | Format |
|---|---|---|
| Creator / Reviewer clients | HTTPS REST `/api/v1/assets` | JSON, errors as RFC 9457 ProblemDetail |
| Malware scanner | HTTPS (vendor API) behind circuit breaker | Vendor JSON → translated to `ScanVerdict` |
| Object storage | S3 API (clients upload bytes with pre-signed URLs) | Binary; vault keeps `StorageKey` + SHA-256 |
| CDN / audit | Asynchronous domain events | `AssetPublished`, `AssetArchived`, … |

Out of scope for this service: image rendition/thumbnail generation, user management, billing.
In this spike the client sends file **metadata** (type, size, SHA-256); issuing pre-signed upload URLs is the next step.

Full C4 diagrams: [`../c4/l1-context.mmd`](../c4/l1-context.mmd), [`../c4/l2-container.mmd`](../c4/l2-container.mmd),
[`../c4/l3-component.mmd`](../c4/l3-component.mmd).

---

## 4. Solution Strategy

| Quality goal | Approach | Where |
|---|---|---|
| Modifiability | **Hexagonal architecture**: pure Java 21 domain, ports for repository, scanner, events | ADR-0001 |
| Data integrity & autonomy | **Database-per-context**: private `vault_metadata_db`; bytes in object storage, never in the DB | ADR-0002 |
| Fault tolerance | **Resilience4j circuit breaker** on the scanner with a **fail-safe fallback** (PENDING, not CLEAN); rate limiter on uploads | ADR-0003 |
| Security integrity | Invariants in the aggregate: scan gate, four-eyes rule, MIME allow-list | `MediaAsset` |
| Design patterns | **Builder** (asset creation), **Adapter** (vendor scanner → port), **State** (lifecycle) | Section 8 |

---

## 5. Building Block View (C4 Level 3 Component View)

```mermaid
graph TD
    subgraph "Presentation (driving adapter)"
        Controller["AssetController"]
        Errors["GlobalExceptionHandler"]
    end
    subgraph "Application"
        Service["AssetApplicationService"]
        Mapper["AssetViewMapper"]
    end
    subgraph "Domain (pure Java 21)"
        Aggregate["MediaAsset + AssetVersion"]
        State["AssetStatus (State)"]
        VO["Value objects"]
        Ports["AssetRepositoryPort, MalwareScannerPort, DomainEventPublisherPort"]
    end
    subgraph "Infrastructure (driven adapters)"
        Repo["InMemoryAssetRepository"]
        Scan["ResilientMalwareScannerAdapter"]
        Pub["SpringDomainEventPublisher"]
        Audit["AuditTrailListener (@Async)"]
    end
    Controller --> Service --> Aggregate
    Service --> Ports
    Repo -.->|implements| Ports
    Scan -.->|implements| Ports
    Pub -.->|implements| Ports
    Pub --> Audit
```

| Package | Contains | May depend on |
|---|---|---|
| `domain.model`, `domain.event`, `domain.port.out` | Aggregate, entity, value objects, events, ports | JDK only |
| `application` | Use cases, commands, read model, mapper | domain |
| `infrastructure.presentation.rest` | Controller, DTOs, error handler | application, domain |
| `infrastructure.persistence / external / messaging / config` | Adapters and Spring wiring | domain, application, frameworks |

These rules are enforced by `ArchitectureFitnessTest` (5 ArchUnit rules).

---

## 6. Runtime View (Key Transaction Flows)

### 6.1 Upload a version (scanner healthy)
```mermaid
sequenceDiagram
    autonumber
    actor Creator
    participant C as AssetController
    participant S as AssetApplicationService
    participant Scan as ResilientMalwareScannerAdapter
    participant A as MediaAsset
    participant R as AssetRepositoryPort
    participant E as EventPublisher (async)

    Creator->>C: POST /api/v1/assets/{id}/versions
    C->>S: uploadVersion(id, cmd)
    S->>R: findById(id)
    S->>Scan: scan(key, sha256, size)
    Scan-->>S: ScanVerdict CLEAN
    S->>A: uploadVersion(type, size, checksum, verdict)
    A-->>S: AssetVersion v{n} + AssetVersionUploaded
    S->>R: save(asset)
    S->>E: publish(AssetVersionUploaded)
    C-->>Creator: 201 Created, Location .../versions/{n}
```

### 6.2 Scanner outage (degraded mode)
```mermaid
sequenceDiagram
    autonumber
    participant S as AssetApplicationService
    participant CB as Circuit breaker "malwareScanner"
    participant V as Vendor scanner
    S->>CB: scan(...)
    alt breaker CLOSED
        CB->>V: HTTPS call
        V--xCB: timeout / 5xx
        CB-->>S: fallback deferScan() = PENDING
    else breaker OPEN (>=50% of last 10 calls failed)
        CB-->>S: fallback immediately, no network call
    end
    Note over S: Version stored with scan PENDING, upload returns 201.<br/>submitForReview() is refused (409) until POST /rescan returns CLEAN.
```

---

## 7. Deployment View

```mermaid
graph TD
    Browser["Web portal / API client"] -->|"HTTPS:443"| Ingress["Ingress / reverse proxy (TLS)"]
    Ingress -->|"HTTP:8080"| Pod1["dam-media-vault container #1<br/>eclipse-temurin:21-jre, user 1001"]
    Ingress -->|"HTTP:8080"| Pod2["dam-media-vault container #2"]
    Pod1 -->|"JDBC:5432"| PG[("PostgreSQL 16<br/>vault_metadata_db")]
    Pod2 -->|"JDBC:5432"| PG
    Pod1 -->|"HTTPS"| Scanner["Scanner vendor"]
    Browser -->|"pre-signed PUT"| S3[("S3 bucket dam-vault-objects")]
```

- Image built by the multi-stage `Dockerfile` (stage 1 runs `mvn verify`; stage 2 JRE only, non-root).
- Probes: `/actuator/health` (includes circuit breaker state), metrics at `/actuator/metrics`.
- Local demo: `./mvnw spring-boot:run` → `http://localhost:8080/swagger-ui.html`.

---

## 8. Cross-Cutting Concepts

- **Error handling:** every error is an RFC 9457 `ProblemDetail` with a stable `type` URI:
  400 (validation, disallowed MIME, malformed id), 404 (unknown asset), 409 (business rule), 429 (rate limit).
- **Invariants & concurrency:** the aggregate checks first and mutates only when all checks pass; the use-case
  service runs one command at a time per aggregate (`synchronized`); the PostgreSQL adapter will use optimistic
  locking on `revision`.
- **GoF patterns:**
  - *Builder* (creational) — `MediaAsset.builder()`: many optional parts, one validated construction point.
  - *Adapter* (structural) — `ResilientMalwareScannerAdapter` turns the vendor `ScanApiClient` into `MalwareScannerPort`.
  - *State* (behavioral) — `AssetStatus` constants own their allowed transitions instead of if/else chains.
- **Asynchronous side-channel:** events are published only after a successful save and handled on a bounded
  `auditExecutor` thread pool, so audit never slows an upload.
- **Security:** MIME allow-list, 500 MiB limit, path-traversal-safe storage keys, four-eyes approval; threat model in
  [`../security-threat-model.md`](../security-threat-model.md).
- **API documentation:** springdoc OpenAPI 3.0 at `/swagger-ui.html`; exported contract in `docs/openapi/contract.json`.
