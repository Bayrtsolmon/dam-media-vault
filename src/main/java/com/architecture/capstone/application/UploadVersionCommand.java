package com.architecture.capstone.application;

/** Metadata of an uploaded file. The bytes themselves go straight to object storage. */
public record UploadVersionCommand(String contentType, long sizeBytes, String sha256) {
}
