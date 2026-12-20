# Digital Asset Management (DAM) & Media Vault — Architectural Capstone

> **Student Name:** Ts. Bayrtsolmon (Ц. Баярцолмон)
> **Student ID:** [your SiSi ID]
> **Assigned Domain:** Digital Asset Management (DAM) & Media Vault
> **Branch:** `spike/dam-media-vault`

---

## 1. Problem Statement & "Before" Anti-Pattern
Marketing and product teams keep brand images, videos and PDFs in shared drives and chat threads. The naive
"upload service" behind such tools is a controller that writes a row and returns 200:

- **No scan gate:** a file is usable the moment it is uploaded, so one infected PDF reaches every website.
- **Self-approval:** whoever uploads can mark the file "approved"; there is no accountability.
- **Rules everywhere:** MIME checks in the controller, size checks in JavaScript, status strings set by any service —
  a new endpoint easily skips a rule.
- **Synchronous vendor call:** the upload thread waits for the antivirus vendor; when the vendor slows down to 10 s,
  all Tomcat threads block and the whole system stops, including reads.

## 2. The "After" Architectural Solution
| Pillar | What this project does |
|---|---|
| 1. DDD | `MediaAsset` aggregate with `AssetVersion` entity and value objects (`ContentType`, `FileSize`, `Checksum`, `StorageKey`, `ScanVerdict`). Invariants: DRAFT-only uploads, same media family, no duplicate file, ≤ 20 versions, scan gate, four-eyes rule, ARCHIVED terminal. Events: `AssetVersionUploaded`, `AssetSubmittedForReview`, `AssetPublished`, `AssetArchived`. See [`docs/contexts.md`](docs/contexts.md). |
| 2. C4 & arc42 | Mermaid L1/L2/L3 in [`docs/c4/`](docs/c4/); arc42 sections 1, 3–8 in [`docs/arc42/`](docs/arc42/architecture-documentation.md). |
| 3. GoF | **Builder** `MediaAsset.builder()`, **Adapter** `ResilientMalwareScannerAdapter`, **State** `AssetStatus`. |
| 4. REST & OpenAPI | Hexagonal layers; 9 endpoints under `/api/v1/assets` returning 201/200/204/400/404/409/429; springdoc at `/swagger-ui.html`; async audit side-channel. Contract: [`docs/openapi/contract.json`](docs/openapi/contract.json). |
| 5. Quality & ADRs | ISO 25010 fault-tolerance scenario [`docs/quality-scenario.md`](docs/quality-scenario.md); Resilience4j circuit breaker (fail-safe PENDING) + rate limiter; 3 ADRs. |
| 6. Security & DevOps | STRIDE [`docs/security-threat-model.md`](docs/security-threat-model.md); multi-stage `Dockerfile`; `.gitlab-ci.yml`; domain unit + MockMvc + ArchUnit tests. |

## 3. How to Run & Verify
```bash
# 1. Unit, MockMvc and ArchUnit tests
./mvnw clean verify          # Windows: mvnw.cmd clean verify

# 2. Run locally
./mvnw spring-boot:run
#    Swagger UI:  http://localhost:8080/swagger-ui.html
#    Health:      http://localhost:8080/actuator/health   (shows circuit breaker state)

# 3. Simulate a scanner outage (uploads get scanStatus PENDING, submit returns 409)
./mvnw spring-boot:run -Dspring-boot.run.arguments=--dam.scanner.simulate-outage=true

# 4. Container
docker build -t dam-media-vault:1.0.0 .
docker run -p 8080:8080 dam-media-vault:1.0.0

# 5. Refresh the exported OpenAPI contract (app running)
curl -s http://localhost:8080/v3/api-docs > docs/openapi/contract.json
```

### Demo with curl
```bash
ID=$(curl -s -X POST localhost:8080/api/v1/assets -H 'Content-Type: application/json' \
  -d '{"ownerId":"designer-07","title":"Hero banner","mediaType":"IMAGE"}' | sed 's/.*"id":"\([^"]*\)".*/\1/')
curl -s -X POST localhost:8080/api/v1/assets/$ID/versions -H 'Content-Type: application/json' \
  -d '{"contentType":"image/png","sizeBytes":2457600,"sha256":"'$(printf 'a%.0s' {1..64})'"}'
curl -s -X POST localhost:8080/api/v1/assets/$ID/submit
curl -s -X POST localhost:8080/api/v1/assets/$ID/approve -H 'X-User-Id: brand-lead-02'
```
A checksum starting with `bad` simulates an infected file (EICAR test signature).

## 4. Architectural Artifacts Index
- **Bounded contexts & glossary:** [`docs/contexts.md`](docs/contexts.md)
- **arc42:** [`docs/arc42/architecture-documentation.md`](docs/arc42/architecture-documentation.md)
- **C4:** [`l1-context`](docs/c4/l1-context.mmd) · [`l2-container`](docs/c4/l2-container.mmd) · [`l3-component`](docs/c4/l3-component.mmd)
- **ADRs:** [`0001-architectural-style`](docs/adr/0001-architectural-style.md) · [`0002-data-isolation`](docs/adr/0002-data-isolation.md) · [`0003-resilience-strategy`](docs/adr/0003-resilience-strategy.md)
- **ISO 25010 scenario & utility tree:** [`docs/quality-scenario.md`](docs/quality-scenario.md)
- **STRIDE threat model:** [`docs/security-threat-model.md`](docs/security-threat-model.md)
- **OpenAPI contract:** [`docs/openapi/contract.json`](docs/openapi/contract.json)

## 5. Code Map
```
src/main/java/com/architecture/capstone/
├── domain/            pure Java 21 (ArchUnit-enforced)
│   ├── model/         MediaAsset (Builder), AssetVersion, AssetStatus (State), value objects
│   ├── event/         DomainEvent + 4 events
│   └── port/out/      AssetRepositoryPort, MalwareScannerPort, DomainEventPublisherPort
├── application/       AssetApplicationService, commands, AssetView + mapper
└── infrastructure/
    ├── presentation/rest/  AssetController, DTOs, GlobalExceptionHandler
    ├── persistence/        InMemoryAssetRepository
    ├── external/           ResilientMalwareScannerAdapter (Adapter + circuit breaker), ScanApiClient
    ├── messaging/          SpringDomainEventPublisher, AuditTrailListener (@Async)
    └── config/             BeanConfig, AsyncConfig, OpenApiConfig
```
