package com.architecture.capstone.infrastructure.presentation.rest;

import com.architecture.capstone.application.AssetView;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;
import java.util.Set;

/** REST request/response contracts (kept apart from the domain model). */
public final class AssetDtos {

    private AssetDtos() { }

    public record CreateAssetRequest(
            @NotBlank @Schema(example = "designer-07") String ownerId,
            @NotBlank @Size(min = 3, max = 120) @Schema(example = "Winter campaign hero banner") String title,
            @NotBlank @Pattern(regexp = "(?i)IMAGE|VIDEO|DOCUMENT") @Schema(example = "IMAGE") String mediaType,
            @Size(max = 10) List<@NotBlank @Size(max = 30) String> tags) {
    }

    public record UploadVersionRequest(
            @NotBlank @Schema(example = "image/png") String contentType,
            @Positive @Schema(example = "2457600") long sizeBytes,
            @NotBlank @Pattern(regexp = "[0-9a-fA-F]{64}")
            @Schema(example = "3f79bb7b435b05321651daefd374cdc681dc06faa65e374e38337b88ca046dea") String sha256) {
    }

    public record VersionResponse(int number, String contentType, long sizeBytes, String sha256,
                                  String storageKey, String scanStatus, String scanDetail, Instant uploadedAt) {
        static VersionResponse from(AssetView.VersionView v) {
            return new VersionResponse(v.number(), v.contentType(), v.sizeBytes(), v.sha256(), v.storageKey(),
                    v.scanStatus(), v.scanDetail(), v.uploadedAt());
        }
    }

    public record AssetResponse(String id, String ownerId, String title, String mediaType, String status,
                                Set<String> tags, Instant createdAt, List<VersionResponse> versions) {
        static AssetResponse from(AssetView v) {
            return new AssetResponse(v.id(), v.ownerId(), v.title(), v.mediaType(), v.status(), v.tags(),
                    v.createdAt(), v.versions().stream().map(VersionResponse::from).toList());
        }
    }
}
