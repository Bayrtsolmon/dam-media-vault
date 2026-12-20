package com.architecture.capstone.domain.model;

/** Identity of the team member who owns an asset (comes from the Identity context). */
public record OwnerId(String value) {
    public OwnerId {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("Owner id cannot be blank");
        }
        value = value.strip();
    }
}
