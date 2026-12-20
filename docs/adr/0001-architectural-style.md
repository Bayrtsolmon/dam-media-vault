# ADR-0001: Hexagonal Ports and Adapters

## Status
Accepted

## Context
The vault's value is in its rules: the scan gate, the four-eyes approval, the MIME allow-list and the version
limits. In a classic controller → service → JPA-entity design these rules end up spread across services and
entities annotated with framework types, so a rule test needs a Spring context and a database, and changing the
scanner vendor or storage provider touches business code. We must also swap the in-memory store for PostgreSQL
and the simulated scanner for a real vendor without rewriting the core.

## Decision
We use **Hexagonal architecture**. `domain` is plain Java 21 (records, enums, one aggregate `MediaAsset`) and
defines outbound ports `AssetRepositoryPort`, `MalwareScannerPort` and `DomainEventPublisherPort`.
`application.AssetApplicationService` orchestrates use cases without Spring annotations and is wired in
`infrastructure.config.BeanConfig`. All framework code lives in `infrastructure` adapters. `ArchitectureFitnessTest`
fails the build if `domain` imports Spring, Jakarta, Resilience4j, Swagger or Jackson, or if `application` imports
`infrastructure` or Spring.

## Consequences

### Positive Consequences
- 32 domain and use-case tests run with only the JDK, no Spring context (milliseconds).
- A PostgreSQL or real-vendor adapter replaces one class; domain and use cases stay untouched.
- Rules live in one place (`MediaAsset`), so the review rules are readable and testable.

### Operational Costs Accepted
1. **Mapping code:** three representations of an asset (aggregate → `AssetView` → REST `AssetResponse`) plus a
   future JPA entity; every new field must be added and mapped in several places.
2. **Manual wiring and indirection:** the service is created by hand in `BeanConfig`, and a call passes through
   controller → service → port → adapter → proxy, which makes stack traces deeper and onboarding slower.

## Rejected Alternatives
- **Classic 3-tier layered architecture with JPA entities as the domain:** fastest to start, but couples rules to
  persistence annotations and needs a database for every rule test — the exact problem above.
- **Full Clean Architecture with one class per use case and presenters:** same dependency rule, but more ceremony
  than a single bounded context with 8 use cases needs; revisit if the context grows.
