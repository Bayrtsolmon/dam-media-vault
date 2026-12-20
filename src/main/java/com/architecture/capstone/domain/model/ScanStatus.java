package com.architecture.capstone.domain.model;

/** Result of the malware scan for one version. PENDING = scanner unavailable, scan deferred. */
public enum ScanStatus {
    PENDING, CLEAN, INFECTED
}
