package com.architecture.capstone.infrastructure.presentation.rest;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.architecture.capstone.infrastructure.external.SimulatedScanApiClient;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

/** HTTP contract: every status code promised in the OpenAPI document is reachable. */
@SpringBootTest
@AutoConfigureMockMvc
class AssetControllerContractTest {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired SimulatedScanApiClient scanApi;
    @Autowired CircuitBreakerRegistry breakers;

    @AfterEach
    void restoreScanner() {
        scanApi.setOutage(false);
        breakers.circuitBreaker("malwareScanner").reset();
    }

    private String createAsset() throws Exception {
        String body = mvc.perform(post("/api/v1/assets").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"ownerId":"designer-07","title":"Hero banner","mediaType":"IMAGE","tags":["campaign"]}
                                """))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", containsString("/api/v1/assets/")))
                .andExpect(jsonPath("$.status").value("DRAFT"))
                .andReturn().getResponse().getContentAsString();
        JsonNode node = json.readTree(body);
        return node.get("id").asText();
    }

    private String upload(String id, String sha) throws Exception {
        return mvc.perform(post("/api/v1/assets/" + id + "/versions").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"contentType\":\"image/png\",\"sizeBytes\":2457600,\"sha256\":\"" + sha + "\"}"))
                .andReturn().getResponse().getContentAsString();
    }

    @Test
    void create201AndGet200() throws Exception {
        String id = createAsset();
        mvc.perform(get("/api/v1/assets/" + id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Hero banner"));
    }

    @Test
    void invalidBody400WithProblemDetail() throws Exception {
        mvc.perform(post("/api/v1/assets").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"ownerId\":\"\",\"title\":\"x\",\"mediaType\":\"HOLOGRAM\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Validation failed"));
    }

    @Test
    void disallowedContentType400() throws Exception {
        String id = createAsset();
        mvc.perform(post("/api/v1/assets/" + id + "/versions").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"contentType\":\"application/x-msdownload\",\"sizeBytes\":10,\"sha256\":\""
                                + "a".repeat(64) + "\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void unknownAsset404() throws Exception {
        mvc.perform(get("/api/v1/assets/" + UUID.randomUUID()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.type").value("https://dam.example/problems/asset-not-found"));
    }

    @Test
    void uploadVersion201ThenDuplicate409() throws Exception {
        String id = createAsset();
        mvc.perform(post("/api/v1/assets/" + id + "/versions").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"contentType\":\"image/png\",\"sizeBytes\":2457600,\"sha256\":\"" + "a".repeat(64) + "\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.number").value(1))
                .andExpect(jsonPath("$.scanStatus").value("CLEAN"));
        mvc.perform(post("/api/v1/assets/" + id + "/versions").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"contentType\":\"image/png\",\"sizeBytes\":2457600,\"sha256\":\"" + "a".repeat(64) + "\"}"))
                .andExpect(status().isConflict());
    }

    @Test
    void reviewFlow200AndFourEyes409() throws Exception {
        String id = createAsset();
        upload(id, "a".repeat(64));
        mvc.perform(post("/api/v1/assets/" + id + "/submit")).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("IN_REVIEW"));
        mvc.perform(post("/api/v1/assets/" + id + "/approve").header("X-User-Id", "designer-07"))
                .andExpect(status().isConflict());
        mvc.perform(post("/api/v1/assets/" + id + "/approve").header("X-User-Id", "brand-lead-02"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PUBLISHED"));
    }

    @Test
    void archive204ThenAgain409() throws Exception {
        String id = createAsset();
        mvc.perform(delete("/api/v1/assets/" + id)).andExpect(status().isNoContent());
        mvc.perform(delete("/api/v1/assets/" + id)).andExpect(status().isConflict());
    }

    @Test
    void scannerOutageDegradesToPendingAndBlocksReview() throws Exception {
        String id = createAsset();
        scanApi.setOutage(true);
        mvc.perform(post("/api/v1/assets/" + id + "/versions").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"contentType\":\"image/png\",\"sizeBytes\":2457600,\"sha256\":\"" + "c".repeat(64) + "\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.scanStatus").value("PENDING"));
        mvc.perform(post("/api/v1/assets/" + id + "/submit")).andExpect(status().isConflict());
        scanApi.setOutage(false);
        mvc.perform(post("/api/v1/assets/" + id + "/rescan")).andExpect(status().isOk())
                .andExpect(jsonPath("$.versions[0].scanStatus").value("CLEAN"));
        mvc.perform(post("/api/v1/assets/" + id + "/submit")).andExpect(status().isOk());
    }

    @Test
    void infectedFileCannotBeSubmitted() throws Exception {
        String id = createAsset();
        upload(id, "bad" + "0".repeat(61));
        mvc.perform(post("/api/v1/assets/" + id + "/submit"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value(containsString("infected")));
    }
}
