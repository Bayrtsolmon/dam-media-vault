package com.architecture.capstone.infrastructure.external;

import java.util.concurrent.atomic.AtomicBoolean;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Stand-in for the vendor's HTTP scanner so the spike runs offline.
 * - A file whose checksum starts with "bad" (hex "bad...") is reported as infected (EICAR test signature).
 * - When an outage is switched on (property or at runtime) every call fails like a timed-out HTTP call.
 */
@Component
public class SimulatedScanApiClient implements ScanApiClient {

    private final AtomicBoolean outage;

    public SimulatedScanApiClient(@Value("${dam.scanner.simulate-outage:false}") boolean outage) {
        this.outage = new AtomicBoolean(outage);
    }

    public void setOutage(boolean on) {
        outage.set(on);
    }

    @Override
    public ScanReport scanObject(String objectUrl, String sha256, long bytes) {
        if (outage.get()) {
            throw new IllegalStateException("Scanner gateway timeout (simulated outage)");
        }
        if (sha256.startsWith("bad")) {
            return new ScanReport(RESULT_THREAT_FOUND, "EICAR-Test-Signature", 12);
        }
        return new ScanReport(RESULT_OK, null, 8);
    }
}
