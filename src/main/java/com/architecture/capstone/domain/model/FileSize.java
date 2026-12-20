package com.architecture.capstone.domain.model;

/** File size in bytes. Must be positive and at most 500 MiB per version. */
public record FileSize(long bytes) implements Comparable<FileSize> {

    public static final long MAX_BYTES = 500L * 1024 * 1024;

    public FileSize {
        if (bytes <= 0) {
            throw new IllegalArgumentException("File size must be positive");
        }
        if (bytes > MAX_BYTES) {
            throw new IllegalArgumentException("File size exceeds 500 MiB limit");
        }
    }

    public static FileSize ofMegabytes(long mb) {
        return new FileSize(mb * 1024 * 1024);
    }

    @Override
    public int compareTo(FileSize other) {
        return Long.compare(bytes, other.bytes);
    }
}
