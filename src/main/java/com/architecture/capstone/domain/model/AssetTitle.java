package com.architecture.capstone.domain.model;

/** Human readable asset title: 3..120 characters. */
public record AssetTitle(String value) {
    public AssetTitle {
        if (value == null) {
            throw new IllegalArgumentException("Title cannot be null");
        }
        value = value.strip();
        if (value.length() < 3 || value.length() > 120) {
            throw new IllegalArgumentException("Title must be 3..120 characters");
        }
    }
}
