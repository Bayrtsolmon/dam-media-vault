# Digital Asset Management (DAM) & Media Vault — Архитектурын capstone төсөл

> **Оюутны нэр:** Ц. Баярцолмон (Ts. Bayrtsolmon)
> **Оюутны код:** 22b1num4484
> **Хичээл:** ICSI304 — Software Architecture & Design
> **Сэдэв (domain):** Digital Asset Management (DAM) & Media Vault
> **Branch:** `spike/dam-media-vault`

---

## 1. Асуудал ба "өмнөх" anti-pattern
Маркетинг, бүтээгдэхүүний багууд брэндийн зураг, видео, PDF файлаа дундын хавтас, чатаар дамжуулж хадгалдаг.
Ийм хэрэгслийн ард байдаг энгийн "upload service" нь зүгээр л мөр бичээд 200 буцаадаг controller байдаг:

- **Вирус шалгалт байхгүй:** файл upload хиймэгц шууд ашиглагдана. Нэг халдвартай PDF бүх вэбсайт руу орно.
- **Өөрөө өөрийгөө батлах:** upload хийсэн хүн өөрөө "approved" гэж тэмдэглэж чадна. Хариуцлага байхгүй.
- **Дүрэм хаа сайгүй тархсан:** MIME шалгалт controller-т, хэмжээний шалгалт JavaScript-д, status-ыг дурын service
  өөрчилнө — шинэ endpoint нэмэхэд дүрмээ алгасах амархан.
- **Гадаад үйлчилгээг синхрон дуудах:** upload хийх thread вирусын сканнерыг хүлээнэ. Сканнер 10 секунд удаашрахад
  Tomcat-ын бүх thread түгжигдэж, унших хүсэлт хүртэл бүх систем зогсоно.

## 2. "Дараах" архитектурын шийдэл
| Тулгуур | Энэ төсөлд юу хийсэн |
|---|---|
| 1. DDD | `MediaAsset` aggregate root, `AssetVersion` entity, value object-ууд (`ContentType`, `FileSize`, `Checksum`, `StorageKey`, `ScanVerdict`). Дүрмүүд (invariants): зөвхөн DRAFT үед upload, ижил media төрөл, давхардсан файлгүй, ≤ 20 хувилбар, вирус шалгалтын хаалга (scan gate), four-eyes дүрэм, ARCHIVED эцсийн төлөв. Domain event-үүд: `AssetVersionUploaded`, `AssetSubmittedForReview`, `AssetPublished`, `AssetArchived`. Дэлгэрэнгүй: [`docs/contexts.md`](docs/contexts.md). |
| 2. C4 & arc42 | Mermaid L1/L2/L3 диаграм [`docs/c4/`](docs/c4/); arc42-ийн 1, 3–8-р хэсэг [`docs/arc42/`](docs/arc42/architecture-documentation.md). |
| 3. GoF загварууд | **Builder** — `MediaAsset.builder()`, **Adapter** — `ResilientMalwareScannerAdapter`, **State** — `AssetStatus`. |
| 4. REST & OpenAPI | Hexagonal давхаргууд; `/api/v1/assets` доор 9 endpoint, 201/200/204/400/404/409/429 хариу; springdoc `/swagger-ui.html`; асинхрон audit side-channel. Гэрээ (contract): [`docs/openapi/contract.json`](docs/openapi/contract.json). |
| 5. Чанар ба ADR | ISO 25010 fault tolerance сценари [`docs/quality-scenario.md`](docs/quality-scenario.md); Resilience4j circuit breaker (fail-safe: PENDING) + rate limiter; 3 ADR. |
| 6. Аюулгүй байдал ба DevOps | STRIDE [`docs/security-threat-model.md`](docs/security-threat-model.md); multi-stage `Dockerfile`; `.gitlab-ci.yml`; domain unit + MockMvc + ArchUnit тестүүд. |

## 3. Ажиллуулах ба шалгах
```bash
# 1. Unit, MockMvc, ArchUnit тестүүд (нийт 49 тест)
./mvnw clean verify          # Windows: .\mvnw.cmd clean verify

# 2. Локалаар ажиллуулах
./mvnw spring-boot:run       # Windows: .\mvnw.cmd spring-boot:run
#    Swagger UI:  http://localhost:8080/swagger-ui.html
#    Health:      http://localhost:8080/actuator/health   (circuit breaker-ийн төлөвийг харуулна)

# 3. Сканнер унасан нөхцөлийг дуурайх (upload нь scanStatus PENDING болж, submit 409 буцаана)
./mvnw spring-boot:run -Dspring-boot.run.arguments=--dam.scanner.simulate-outage=true
#    Windows: .\mvnw.cmd spring-boot:run "-Dspring-boot.run.arguments=--dam.scanner.simulate-outage=true"

# 4. Container
docker build -t dam-media-vault:1.0.0 .
docker run -p 8080:8080 dam-media-vault:1.0.0

# 5. OpenAPI гэрээг шинэчлэх (апп ажиллаж байх үед)
curl -s http://localhost:8080/v3/api-docs > docs/openapi/contract.json
```

### Swagger UI-аар туршиж үзэх (хамгийн хялбар)
1. **POST /api/v1/assets** — asset үүсгэнэ → **201**, хариунаас `id`-г хуулна.
   ```json
   {"ownerId":"designer-07","title":"Winter campaign banner","mediaType":"IMAGE","tags":["winter"]}
   ```
2. **POST /api/v1/assets/{id}/versions** — файлын хувилбар нэмнэ → **201**, `scanStatus: CLEAN`.
   ```json
   {"contentType":"image/png","sizeBytes":2457600,"sha256":"3f79bb7b435b05321651daefd374cdc681dc06faa65e374e38337b88ca046dea"}
   ```
3. **POST /api/v1/assets/{id}/submit** — хянуулахаар илгээнэ → `IN_REVIEW`.
4. **POST /api/v1/assets/{id}/approve**, `X-User-Id: reviewer-01` → `PUBLISHED`.

**Дүрмүүдийг шалгах:**
- 4-р алхамд `X-User-Id: designer-07` (эзэмшигч өөрөө) гэвэл → **409** (four-eyes дүрэм).
- `sha256` нь `bad`-аар эхэлбэл сканнер халдвартай гэж үзнэ (EICAR test signature) → submit **409**.

### curl-аар (Git Bash / Linux)
```bash
ID=$(curl -s -X POST localhost:8080/api/v1/assets -H 'Content-Type: application/json' \
  -d '{"ownerId":"designer-07","title":"Hero banner","mediaType":"IMAGE"}' | sed 's/.*"id":"\([^"]*\)".*/\1/')
curl -s -X POST localhost:8080/api/v1/assets/$ID/versions -H 'Content-Type: application/json' \
  -d '{"contentType":"image/png","sizeBytes":2457600,"sha256":"'$(printf 'a%.0s' {1..64})'"}'
curl -s -X POST localhost:8080/api/v1/assets/$ID/submit
curl -s -X POST localhost:8080/api/v1/assets/$ID/approve -H 'X-User-Id: brand-lead-02'
```

## 4. Архитектурын баримт бичгүүд
- **Bounded context ба нэр томьёоны толь:** [`docs/contexts.md`](docs/contexts.md)
- **arc42:** [`docs/arc42/architecture-documentation.md`](docs/arc42/architecture-documentation.md)
- **C4:** [`l1-context`](docs/c4/l1-context.mmd) · [`l2-container`](docs/c4/l2-container.mmd) · [`l3-component`](docs/c4/l3-component.mmd)
- **ADR-ууд:** [`0001-architectural-style`](docs/adr/0001-architectural-style.md) · [`0002-data-isolation`](docs/adr/0002-data-isolation.md) · [`0003-resilience-strategy`](docs/adr/0003-resilience-strategy.md)
- **ISO 25010 сценари ба utility tree:** [`docs/quality-scenario.md`](docs/quality-scenario.md)
- **STRIDE аюулын загвар:** [`docs/security-threat-model.md`](docs/security-threat-model.md)
- **OpenAPI гэрээ:** [`docs/openapi/contract.json`](docs/openapi/contract.json)

## 5. Кодын бүтэц
```
src/main/java/com/architecture/capstone/
├── domain/            цэвэр Java 21 (Spring-гүй, ArchUnit-аар шалгагдана)
│   ├── model/         MediaAsset (Builder), AssetVersion, AssetStatus (State), value object-ууд
│   ├── event/         DomainEvent + 4 event
│   └── port/out/      AssetRepositoryPort, MalwareScannerPort, DomainEventPublisherPort
├── application/       AssetApplicationService, command-ууд, AssetView + mapper
└── infrastructure/
    ├── presentation/rest/  AssetController, DTO-ууд, GlobalExceptionHandler
    ├── persistence/        InMemoryAssetRepository
    ├── external/           ResilientMalwareScannerAdapter (Adapter + circuit breaker), ScanApiClient
    ├── messaging/          SpringDomainEventPublisher, AuditTrailListener (@Async)
    └── config/             BeanConfig, AsyncConfig, OpenApiConfig
```

**Хамаарлын дүрэм:** хамаарал үргэлж дотогш чиглэнэ — `infrastructure` → `application` → `domain`.
`domain` нь Spring, `application`, `infrastructure`-ээс хамаарахгүй (`ArchitectureFitnessTest` шалгана).

## 6. Мэдэгдэж буй хязгаарлалт (цаашид сайжруулах)
- **Өгөгдөл санах ойд хадгалагдана** (`InMemoryAssetRepository`) — апп унтрахад устна. `AssetRepositoryPort`-ийн
  ард байгаа тул JPA + Flyway адаптер нэмэхэд domain өөрчлөгдөхгүй.
- **Файлын өөрийнх нь байт хадгалагдахгүй** — зөвхөн metadata (төрөл, хэмжээ, SHA-256, `storageKey`). Бодит системд
  файл object storage (жишээ нь S3)-д хадгалагдана.
- **Вирусын сканнер дуурайлгасан** (`SimulatedScanApiClient`).
- **Нэвтрэлт (authentication) байхгүй** — шалгагчийн ID-г `X-User-Id` header-ээр авна. Дараагийн алхам: Spring Security + JWT.
- **Нэг JVM** — олон instance болгоход хуваалцсан repository болон message broker шаардлагатай.
