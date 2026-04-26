package io.superfans.meridian.usage.summary;

import io.superfans.meridian.BaseIntegrationTest;
import org.junit.jupiter.api.Test;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class UsageSummaryControllerIT extends BaseIntegrationTest {

    @Test
    void summary_emptyMonth_returnsZeros() throws Exception {
        // given — tenant with no events
        String tenantId = createTenant("EmptyT", "GROWTH");

        // when // then
        mockMvc.perform(get("/api/v1/tenants/{id}/usage/summary", tenantId)
                        .param("month", "2024-01"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalRequests").value(0))
                .andExpect(jsonPath("$.acceptedRequests").value(0))
                .andExpect(jsonPath("$.peakUsageDay").value(org.hamcrest.Matchers.nullValue()))
                .andExpect(jsonPath("$.topEndpoints.length()").value(0));
    }

    @Test
    void summary_withEvents_aggregatesCorrectly() throws Exception {
        // given — 3 events on day 1, 5 events on day 14 (day 14 is the peak)
        String tenantId = createTenant("Aggreg", "GROWTH");
        postUsage(tenantId, "/a", 100, "2025-08-01T10:00:00Z");
        postUsage(tenantId, "/a", 110, "2025-08-01T10:01:00Z");
        postUsage(tenantId, "/a", 120, "2025-08-01T10:02:00Z");
        postUsage(tenantId, "/b", 200, "2025-08-14T10:00:00Z");
        postUsage(tenantId, "/b", 210, "2025-08-14T10:01:00Z");
        postUsage(tenantId, "/b", 220, "2025-08-14T10:02:00Z");
        postUsage(tenantId, "/b", 230, "2025-08-14T10:03:00Z");
        postUsage(tenantId, "/b", 240, "2025-08-14T10:04:00Z");

        // when // then
        mockMvc.perform(get("/api/v1/tenants/{id}/usage/summary", tenantId)
                        .param("month", "2025-08"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalRequests").value(8))
                .andExpect(jsonPath("$.acceptedRequests").value(8))
                .andExpect(jsonPath("$.rejectedRequests").value(0))
                .andExpect(jsonPath("$.peakUsageDay").value("2025-08-14"))
                .andExpect(jsonPath("$.peakUsageDayRequests").value(5))
                .andExpect(jsonPath("$.topEndpoints[0].endpoint").value("/b"))
                .andExpect(jsonPath("$.topEndpoints[0].requests").value(5));
    }

    @Test
    void summary_unknownTenant_returns404() throws Exception {
        mockMvc.perform(get("/api/v1/tenants/{id}/usage/summary", "00000000-0000-0000-0000-000000000000")
                        .param("month", "2025-08"))
                .andExpect(status().isNotFound());
    }

    @Test
    void summary_invalidMonth_returns400() throws Exception {
        String tenantId = createTenant("Bad", "STARTER");
        mockMvc.perform(get("/api/v1/tenants/{id}/usage/summary", tenantId)
                        .param("month", "not-a-month"))
                .andExpect(status().isBadRequest());
    }

    private void postUsage(String tenantId, String endpoint, int responseTimeMs, String calledAt) throws Exception {
        mockMvc.perform(post("/api/v1/tenants/{id}/usage", tenantId)
                        .contentType("application/json")
                        .content("""
                                    { "endpoint":"%s","method":"GET","responseStatus":200,
                                      "responseTimeMs":%d,"bytesTransferred":100,"calledAt":"%s" }
                                """.formatted(endpoint, responseTimeMs, calledAt)))
                .andExpect(status().isOk());
    }
}