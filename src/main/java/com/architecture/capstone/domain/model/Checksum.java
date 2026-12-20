package com.architecture.capstone.domain.model;

import java.util.regex.Pattern;

/** SHA-256 checksum of a file, 64 lowercase hex characters. Two versions with the same checksum are the same file. */
public record Checksum(String sha256) {

    private static final Pattern HEX64 = Pattern.compile("[0-9a-f]{64}");

    public Checksum {
        if (sha256 == null) {
            throw new IllegalArgumentException("Checksum cannot be null");
        }
        sha256 = sha256.strip().toLowerCase();
        if (!HEX64.matcher(sha256).matches()) {
            throw new IllegalArgumentException("Checksum must be a 64-character SHA-256 hex string");
        }
    }
}
