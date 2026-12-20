package com.architecture.capstone.domain.model;

import java.util.Map;

/** Allowed MIME type. Only an explicit allow-list is accepted (no executables, no scripts). */
public record ContentType(String mime) {

    private static final Map<String, MediaType> ALLOWED = Map.of(
            "image/png", MediaType.IMAGE,
            "image/jpeg", MediaType.IMAGE,
            "image/webp", MediaType.IMAGE,
            "video/mp4", MediaType.VIDEO,
            "video/webm", MediaType.VIDEO,
            "application/pdf", MediaType.DOCUMENT);

    public ContentType {
        if (mime == null) {
            throw new IllegalArgumentException("Content type cannot be null");
        }
        mime = mime.strip().toLowerCase();
        if (!ALLOWED.containsKey(mime)) {
            throw new IllegalArgumentException("Content type not allowed: " + mime);
        }
    }

    public MediaType mediaType() {
        return ALLOWED.get(mime);
    }
}
