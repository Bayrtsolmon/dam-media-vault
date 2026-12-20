package com.architecture.capstone.infrastructure;

import static org.junit.jupiter.api.Assertions.assertTrue;

import com.architecture.capstone.application.AssetApplicationService;
import com.architecture.capstone.application.CreateAssetCommand;
import com.architecture.capstone.application.UploadVersionCommand;
import com.architecture.capstone.domain.event.AssetVersionUploaded;
import com.architecture.capstone.domain.model.AssetId;
import com.architecture.capstone.infrastructure.messaging.AuditTrailListener;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

/** The async side-channel receives events without the aggregate knowing about the listener. */
@SpringBootTest
class AuditTrailListenerTest {

    @Autowired AssetApplicationService service;
    @Autowired AuditTrailListener audit;

    @Test
    void uploadEventReachesAuditTrailAsynchronously() throws Exception {
        AssetId id = AssetId.of(service.createAsset(
                new CreateAssetCommand("auditor-test", "Audit test asset", "DOCUMENT", List.of())).id());
        service.uploadVersion(id, new UploadVersionCommand("application/pdf", 4096, "d".repeat(64)));
        long deadline = System.currentTimeMillis() + 3000;
        while (System.currentTimeMillis() < deadline
                && audit.trail().stream().noneMatch(e -> e instanceof AssetVersionUploaded && e.assetId().equals(id))) {
            Thread.sleep(25);
        }
        assertTrue(audit.trail().stream().anyMatch(e -> e instanceof AssetVersionUploaded && e.assetId().equals(id)));
    }
}
