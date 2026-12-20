package com.architecture.capstone.infrastructure.presentation.rest;

import com.architecture.capstone.application.AssetApplicationService;
import com.architecture.capstone.application.AssetView;
import com.architecture.capstone.application.CreateAssetCommand;
import com.architecture.capstone.application.UploadVersionCommand;
import com.architecture.capstone.domain.model.AssetId;
import com.architecture.capstone.domain.model.OwnerId;
import com.architecture.capstone.infrastructure.presentation.rest.AssetDtos.AssetResponse;
import com.architecture.capstone.infrastructure.presentation.rest.AssetDtos.CreateAssetRequest;
import com.architecture.capstone.infrastructure.presentation.rest.AssetDtos.UploadVersionRequest;
import com.architecture.capstone.infrastructure.presentation.rest.AssetDtos.VersionResponse;
import io.github.resilience4j.ratelimiter.annotation.RateLimiter;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.headers.Header;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

/** Driving adapter: HTTP/JSON in, use-case calls out. No business rules here. */
@RestController
@RequestMapping("/api/v1/assets")
@Tag(name = "Assets", description = "Media asset lifecycle: create, upload versions, review, publish, archive")
public class AssetController {

    private final AssetApplicationService service;

    public AssetController(AssetApplicationService service) {
        this.service = service;
    }

    @PostMapping
    @Operation(summary = "Create a draft asset")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Created", headers = @Header(name = "Location")),
            @ApiResponse(responseCode = "400", description = "Invalid request")})
    public ResponseEntity<AssetResponse> create(@Valid @RequestBody CreateAssetRequest req) {
        AssetView created = service.createAsset(
                new CreateAssetCommand(req.ownerId(), req.title(), req.mediaType(), req.tags()));
        URI location = ServletUriComponentsBuilder.fromCurrentRequest().path("/{id}")
                .buildAndExpand(created.id()).toUri();
        return ResponseEntity.created(location).body(AssetResponse.from(created));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get an asset with all its versions")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Found"),
            @ApiResponse(responseCode = "400", description = "Malformed id"),
            @ApiResponse(responseCode = "404", description = "No such asset")})
    public AssetResponse get(@PathVariable String id) {
        return AssetResponse.from(service.get(AssetId.of(id)));
    }

    @GetMapping
    @Operation(summary = "List the assets of one owner")
    @ApiResponse(responseCode = "200", description = "List (possibly empty)")
    public List<AssetResponse> listByOwner(@RequestParam String owner) {
        return service.listByOwner(new OwnerId(owner)).stream().map(AssetResponse::from).toList();
    }

    @PostMapping("/{id}/versions")
    @RateLimiter(name = "uploadApi")
    @Operation(summary = "Upload a new version (metadata; bytes go to object storage). Triggers a malware scan.")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Version stored (scan CLEAN, INFECTED or PENDING)",
                    headers = @Header(name = "Location")),
            @ApiResponse(responseCode = "400", description = "Invalid metadata or content type not allowed"),
            @ApiResponse(responseCode = "404", description = "No such asset"),
            @ApiResponse(responseCode = "409", description = "Asset not DRAFT, wrong media family or duplicate file"),
            @ApiResponse(responseCode = "429", description = "Upload rate limit exceeded")})
    public ResponseEntity<VersionResponse> uploadVersion(@PathVariable String id,
                                                         @Valid @RequestBody UploadVersionRequest req) {
        AssetView.VersionView v = service.uploadVersion(AssetId.of(id),
                new UploadVersionCommand(req.contentType(), req.sizeBytes(), req.sha256()));
        URI location = ServletUriComponentsBuilder.fromCurrentRequest().path("/{n}")
                .buildAndExpand(v.number()).toUri();
        return ResponseEntity.created(location).body(VersionResponse.from(v));
    }

    @PostMapping("/{id}/submit")
    @Operation(summary = "Submit the asset for review (latest version must be scanned CLEAN)")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Now IN_REVIEW"),
            @ApiResponse(responseCode = "404", description = "No such asset"),
            @ApiResponse(responseCode = "409", description = "Scan pending/infected or wrong status")})
    public AssetResponse submit(@PathVariable String id) {
        return AssetResponse.from(service.submitForReview(AssetId.of(id)));
    }

    @PostMapping("/{id}/approve")
    @Operation(summary = "Approve and publish (reviewer must not be the owner)")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Now PUBLISHED"),
            @ApiResponse(responseCode = "404", description = "No such asset"),
            @ApiResponse(responseCode = "409", description = "Not in review or four-eyes rule violated")})
    public AssetResponse approve(@PathVariable String id, @RequestHeader("X-User-Id") String reviewer) {
        return AssetResponse.from(service.approve(AssetId.of(id), new OwnerId(reviewer)));
    }

    @PostMapping("/{id}/reject")
    @Operation(summary = "Send the asset back to DRAFT")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Back to DRAFT"),
            @ApiResponse(responseCode = "409", description = "Not in review")})
    public AssetResponse reject(@PathVariable String id) {
        return AssetResponse.from(service.reject(AssetId.of(id)));
    }

    @PostMapping("/{id}/rescan")
    @Operation(summary = "Re-run deferred (PENDING) malware scans")
    @ApiResponse(responseCode = "200", description = "Rescanned")
    public AssetResponse rescan(@PathVariable String id) {
        return AssetResponse.from(service.rescanPending(AssetId.of(id)));
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Archive the asset (soft delete; history is kept)")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Archived"),
            @ApiResponse(responseCode = "404", description = "No such asset"),
            @ApiResponse(responseCode = "409", description = "Already archived")})
    public ResponseEntity<Void> archive(@PathVariable String id) {
        service.archive(AssetId.of(id));
        return ResponseEntity.noContent().build();
    }
}
