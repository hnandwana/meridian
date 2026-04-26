package io.superfans.meridian.tenant;

import io.superfans.meridian.BaseIntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Integration tests for TenantController.
 * Hits real HTTP endpoints → controller → service → Postgres (via Testcontainers).
 */
class TenantControllerIT extends BaseIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    private static final String BASE = "/api/v1/tenants";

    // ── POST /api/v1/tenants ──────────────────────────────────────────────────

    @Test
    void createTenant_validRequest_returns201WithBody() throws Exception {
        mockMvc.perform(post(BASE)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Acme Corp","plan":"GROWTH"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNotEmpty())
                .andExpect(jsonPath("$.name").value("Acme Corp"))
                .andExpect(jsonPath("$.plan").value("GROWTH"))
                .andExpect(jsonPath("$.createdAt").isNotEmpty())
                .andExpect(jsonPath("$.updatedAt").isNotEmpty());
    }

    @Test
    void createTenant_missingName_returns400() throws Exception {
        mockMvc.perform(post(BASE)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"plan":"STARTER"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("validation_error"));
    }

    @Test
    void createTenant_missingPlan_returns400() throws Exception {
        mockMvc.perform(post(BASE)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"No Plan Co"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("validation_error"));
    }

    @Test
    void createTenant_invalidPlanEnum_returns400() throws Exception {
        mockMvc.perform(post(BASE)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Bad Plan Co","plan":"STARTE"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("malformed_request"));
    }

    // ── GET /api/v1/tenants/{tenantId} ────────────────────────────────────────

    @Test
    void getTenant_exists_returns200() throws Exception {
        // first create one
        String resp = mockMvc.perform(post(BASE)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Get Me","plan":"STARTER"}
                                """))
                .andReturn().getResponse().getContentAsString();

        String id = extractId(resp);

        mockMvc.perform(get(BASE + "/" + id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id))
                .andExpect(jsonPath("$.name").value("Get Me"))
                .andExpect(jsonPath("$.plan").value("STARTER"));
    }

    @Test
    void getTenant_notFound_returns404() throws Exception {
        mockMvc.perform(get(BASE + "/00000000-0000-0000-0000-000000000000"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("not_found"));
    }

    @Test
    void getTenant_badUuid_returns400() throws Exception {
        mockMvc.perform(get(BASE + "/not-a-uuid"))
                .andExpect(status().isBadRequest());
    }

    // ── PATCH /api/v1/tenants/{tenantId} ─────────────────────────────────────

    @Test
    void updateTenant_nameOnly_updatesName() throws Exception {
        String id = createAndGetId("Patch Me", "GROWTH");

        mockMvc.perform(patch(BASE + "/" + id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Updated Name"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Updated Name"))
                .andExpect(jsonPath("$.plan").value("GROWTH")); // unchanged
    }

    @Test
    void updateTenant_planOnly_updatesPlan() throws Exception {
        String id = createAndGetId("Plan Changer", "STARTER");

        mockMvc.perform(patch(BASE + "/" + id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"plan":"ENTERPRISE"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.plan").value("ENTERPRISE"))
                .andExpect(jsonPath("$.name").value("Plan Changer")); // unchanged
    }

    @Test
    void updateTenant_emptyBody_returnsUnchangedTenant() throws Exception {
        String id = createAndGetId("Unchanged", "GROWTH");

        mockMvc.perform(patch(BASE + "/" + id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Unchanged"))
                .andExpect(jsonPath("$.plan").value("GROWTH"));
    }

    @Test
    void updateTenant_blankName_doesNotUpdateName() throws Exception {
        String id = createAndGetId("Keep This Name", "GROWTH");

        mockMvc.perform(patch(BASE + "/" + id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"   "}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Keep This Name")); // unchanged
    }

    @Test
    void updateTenant_unknownField_returns400() throws Exception {
        String id = createAndGetId("Strict Patch", "STARTER");

        mockMvc.perform(patch(BASE + "/" + id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"unknownField":"oops"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("malformed_request"));
    }

    @Test
    void updateTenant_notFound_returns404() throws Exception {
        mockMvc.perform(patch(BASE + "/00000000-0000-0000-0000-000000000000")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Ghost"}
                                """))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("not_found"));
    }

    // ── GET /api/v1/tenants/{tenantId}/plan ───────────────────────────────────

    @Test
    void getPlan_exists_returnsPlanDetails() throws Exception {
        String id = createAndGetId("Plan Tenant", "ENTERPRISE");

        mockMvc.perform(get(BASE + "/" + id + "/plan"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("ENTERPRISE"))
                .andExpect(jsonPath("$.requestsPerMinute").isNumber())
                .andExpect(jsonPath("$.requestsPerDay").isNumber())
                .andExpect(jsonPath("$.includedMonthlyRequests").isNumber())
                .andExpect(jsonPath("$.overageRateUsd").isNotEmpty());
    }

    @Test
    void getPlan_tenantNotFound_returns404() throws Exception {
        mockMvc.perform(get(BASE + "/00000000-0000-0000-0000-000000000000/plan"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("not_found"));
    }

    // ── helpers ───────────────────────────────────────────────────────────────

    private String createAndGetId(String name, String plan) throws Exception {
        String resp = mockMvc.perform(post(BASE)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(String.format("""
                                {"name":"%s","plan":"%s"}
                                """, name, plan)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return extractId(resp);
    }

    private static String extractId(String json) {
        // simple regex-free extraction to avoid extra dependencies
        int start = json.indexOf("\"id\":\"") + 6;
        int end = json.indexOf("\"", start);
        return json.substring(start, end);
    }
}