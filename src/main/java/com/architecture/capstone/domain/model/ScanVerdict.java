package com.architecture.capstone.domain.model;

import java.util.Objects;

/** What the malware scanner said about a file. */
public record ScanVerdict(ScanStatus status, String detail) {
    public ScanVerdict {
        Objects.requireNonNull(status, "Scan status cannot be null");
        detail = detail == null ? "" : detail;
    }

    public static ScanVerdict clean() {
        return new ScanVerdict(ScanStatus.CLEAN, "No threats found");
    }

    public static ScanVerdict infected(String signature) {
        return new ScanVerdict(ScanStatus.INFECTED, signature);
    }

    public static ScanVerdict deferred(String reason) {
        return new ScanVerdict(ScanStatus.PENDING, reason);
    }
}
