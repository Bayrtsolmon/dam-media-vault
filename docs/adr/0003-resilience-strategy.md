# ADR-0003: Fail-Safe Scanner Circuit Breaker

## Status
Accepted

## Context
Every upload calls the external malware scanner. The vendor sometimes answers in 10+ seconds or fails. A blocked
call holds a Tomcat worker thread; during a vendor incident all threads wait and the whole vault stops answering,
even for reads. Simply skipping the scan when it fails (fail-open) would let unscanned files be published, which
breaks the security quality goal.

## Decision
- `ResilientMalwareScannerAdapter.scan()` is protected by a **Resilience4j circuit breaker** `malwareScanner`:
  count-based window of 10 calls, minimum 4, OPEN when ≥ 50% fail or are slower than 2 s, 10 s wait, 2 trial calls
  in HALF_OPEN.
- The fallback `deferScan()` returns **`ScanVerdict.PENDING`**, never CLEAN (**fail-safe**). The upload is stored
  and answered with 201; the aggregate refuses `submitForReview()` (409) until `POST /{id}/rescan` returns CLEAN.
- A **rate limiter** `uploadApi` (20 uploads per second, no waiting) on the upload endpoint returns 429 instead of
  queueing threads under bursts.
- Breaker state is exposed at `/actuator/health` and `/actuator/circuitbreakers`.

## Consequences

### Positive Consequences
- During a scanner outage uploads keep working and fail fast (no thread exhaustion).
- No unscanned or infected file can ever be published — availability is gained without giving up integrity.
- Operators can see breaker state in health checks.

### Operational Costs Accepted
1. **Delayed publication and extra work:** assets uploaded during an outage wait in PENDING; someone (or a scheduled
   job) must trigger rescans, and reviewers may be blocked for the length of the outage.
2. **Tuning and memory:** breaker thresholds are sensitivity points — too low trips on normal jitter, too high reacts
   late — and the sliding window and per-instance state use heap memory and must be monitored per replica.

## Rejected Alternatives
- **Timeout + retry only:** still holds threads for the timeout, and retries add load to a sick vendor.
- **Fail-open (treat scanner errors as CLEAN):** maximum availability, but violates the security goal; one outage
  could publish malware to every website using the CDN.
