package com.architecture.capstone.infrastructure.external;

/**
 * Third-party malware scanning API, in its OWN vocabulary (object URL + numeric result codes).
 * The domain never sees this interface; ResilientMalwareScannerAdapter translates it.
 */
public interface ScanApiClient {

    /** Result codes of the vendor API. */
    int RESULT_OK = 0;
    int RESULT_THREAT_FOUND = 1;

    ScanReport scanObject(String objectUrl, String sha256, long bytes);

    record ScanReport(int resultCode, String threatName, long scanMillis) {
    }
}
