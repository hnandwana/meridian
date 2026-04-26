package io.superfans.meridian.usage;

import io.superfans.meridian.BaseIntegrationTest;
import org.junit.jupiter.api.Test;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Integration tests for UsageController.
 * Container setup (Postgres + Redis) is inherited from BaseIntegrationTest.
 */
class UsageControllerIT extends BaseIntegrationTest {

    private static final String FROM = "2025-01-01";
    private static final String TO = "2025-12-31";

    @Test
    void recordUsage_returns200AndPersists() throws Exception {
        // given
        String tenantId = createTenant("Acme", "GROWTH");

        // when
        mockMvc.perform(post("/api/v1/tenants/{id}/usage", tenantId)
                        .contentType("application/json")
                        .content("""
                                    {
                                      "endpoint": "/api/v1/documents/search",
                                      "method": "GET",
                                      "responseStatus": 200,
                                      "responseTimeMs": 142,
                                      "bytesTransferred": 4096,
                                      "calledAt": "2025-08-01T10:23:44Z"
                                    }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accepted").value(true))
                .andExpect(jsonPath("$.rateLimitStatus.limitPerMinute").value(100))
                .andExpect(jsonPath("$.rateLimitStatus.limitPerDay").value(10000));

        // then — event is persisted and appears in the list
        mockMvc.perform(get("/api/v1/tenants/{id}/usage", tenantId)
                        .param("from", FROM)
                        .param("to", TO))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].endpoint").value("/api/v1/documents/search"));
    }

    @Test
    void recordUsage_unknownTenant_returns404() throws Exception {
        mockMvc.perform(post("/api/v1/tenants/{id}/usage", "00000000-0000-0000-0000-000000000000")
                        .contentType("application/json")
                        .content("""
                                    { "endpoint":"/x","method":"GET","responseStatus":200,
                                      "responseTimeMs":1,"bytesTransferred":0,
                                      "calledAt":"2025-08-01T10:00:00Z" }
                                """))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("not_found"));
    }

    @Test
    void recordUsage_invalidBody_returns400() throws Exception {
        String tenantId = createTenant("Acme2", "STARTER");
        mockMvc.perform(post("/api/v1/tenants/{id}/usage", tenantId)
                        .contentType("application/json")
                        .content("""
                                    { "endpoint":"", "method":"get", "responseStatus":99,
                                      "responseTimeMs":-1, "bytesTransferred":-1, "calledAt":"not-a-date" }
                                """))
                .andExpect(status().isBadRequest());
    }

    @Test
    void listUsage_returnsPaginatedEventsNewestFirst() throws Exception {
        // given — 3 events at different times
        String tenantId = createTenant("Listy", "GROWTH");
        postUsage(tenantId, "/a", "2025-08-01T10:00:00Z");
        postUsage(tenantId, "/b", "2025-08-01T10:01:00Z");
        postUsage(tenantId, "/c", "2025-08-01T10:02:00Z");

        // when — request page 0, size 2
        // then — newest first, total is 3
        mockMvc.perform(get("/api/v1/tenants/{id}/usage", tenantId)
                        .param("from", FROM)
                        .param("to", TO)
                        .param("page", "0")
                        .param("size", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(2))
                .andExpect(jsonPath("$.totalElements").value(3))
                .andExpect(jsonPath("$.content[0].endpoint").value("/c"));
    }

    @Test
    void listUsage_filtersByCalledAtRange() throws Exception {
        // given — events spread across January, August, December
        String tenantId = createTenant("Filterable", "GROWTH");
        postUsage(tenantId, "/jan", "2025-01-15T10:00:00Z");
        postUsage(tenantId, "/aug", "2025-08-15T10:00:00Z");
        postUsage(tenantId, "/dec", "2025-12-15T10:00:00Z");

        // when — filter to August only
        // then — only the August event is returned
        mockMvc.perform(get("/api/v1/tenants/{id}/usage", tenantId)
                        .param("from", "2025-08-01")
                        .param("to", "2025-08-31"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].endpoint").value("/aug"));
    }

    @Test
    void listUsage_missingFromTo_returns400() throws Exception {
        String tenantId = createTenant("MissingParams", "STARTER");
        mockMvc.perform(get("/api/v1/tenants/{id}/usage", tenantId))
                .andExpect(status().isBadRequest());
    }

    @Test
    void listUsage_pageSizeExceedsMax_returns400() throws Exception {
        String tenantId = createTenant("Valid", "STARTER");
        mockMvc.perform(get("/api/v1/tenants/{id}/usage", tenantId)
                        .param("from", FROM)
                        .param("to", TO)
                        .param("size", "500"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("validation_error"));
    }

    private void postUsage(String tenantId, String endpoint, String calledAt) throws Exception {
        mockMvc.perform(post("/api/v1/tenants/{id}/usage", tenantId)
                        .contentType("application/json")
                        .content("""
                                    { "endpoint":"%s","method":"GET","responseStatus":200,
                                      "responseTimeMs":10,"bytesTransferred":100,"calledAt":"%s" }
                                """.formatted(endpoint, calledAt)))
                .andExpect(status().isOk());
    }
}