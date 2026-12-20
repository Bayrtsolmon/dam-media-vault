# ISO 25010 Quality Attribute Scenario: Reliability — Fault Tolerance

**Scenario QS-1: Malware scanner outage during a campaign upload rush**

| Dimension | Specification & Metric |
|---|---|
| **Source** | External malware-scanning vendor (Generic context) |
| **Stimulus** | Scanner calls time out after > 2 s or return HTTP 5xx for 15 minutes while creators upload ~20 files/second |
| **Environment** | Normal operation at campaign launch peak; 2 service replicas; breaker initially CLOSED |
| **Artifact** | `ResilientMalwareScannerAdapter` behind `MalwareScannerPort`, Resilience4j circuit breaker `malwareScanner`, `MediaAsset` scan gate |
| **Response** | After ≥ 50% of the last 10 calls fail, the breaker goes OPEN and calls `deferScan()` without a network call; versions are stored with scan PENDING and the upload returns 201; submit for review is refused with 409 until a rescan is CLEAN; breaker probes the vendor every 10 s (HALF_OPEN) and closes when it recovers |
| **Response Measure** | 100% of uploads during the outage answered; p99 upload latency < 50 ms while OPEN; 0 Tomcat threads blocked on the scanner; 0 assets with a non-CLEAN latest version published; breaker closed within 30 s after vendor recovery |

Verified in code by `AssetControllerContractTest.scannerOutageDegradesToPendingAndBlocksReview`,
`AssetApplicationServiceTest.scannerOutageDefersScanAndRescanUnblocksReview` and
`ResilientMalwareScannerAdapterTest.fallbackDefersInsteadOfFailingOpen`.

## Utility Tree

| Quality attribute | Refinement | Scenario | (Importance, Difficulty) |
|---|---|---|---|
| Reliability | Fault tolerance | QS-1 scanner outage (above) | **(H, H)** |
| Security | Integrity | Owner tries to approve own asset → 409, 0 self-approved assets | (H, M) |
| Security | Integrity | Upload of `application/x-msdownload` → 400, never stored | (H, L) |
| Performance efficiency | Time behaviour | Burst of 100 uploads/s → excess gets 429 in < 10 ms, p95 of accepted < 200 ms | (M, M) |
| Maintainability | Modifiability | Replace scanner vendor by writing one new adapter, 0 domain changes | (M, L) |

## Sensitivity and trade-off points
- **Failure-rate threshold (50%) and wait duration (10 s):** sensitivity point for availability vs. publication delay.
- **Fail-safe PENDING fallback:** trade-off point — availability of uploads is kept, availability of *publishing* is
  deliberately sacrificed for integrity.
