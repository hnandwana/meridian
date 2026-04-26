package io.superfans.meridian.tenant;

import io.superfans.meridian.BaseIntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Integration tests for TenantController.
 * Hits real HTTP endpoints → controller → service → Postgres (via Testcontainers).
 */
class TenantControllerIT extends BaseIntegrationTest {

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
        // given
        String id = createTenant("Get Me", "STARTER");

        // when / then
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
        // given
        String id = createTenant("Patch Me", "GROWTH");

        // when / then
        mockMvc.perform(patch(BASE + "/" + id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Updated Name"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Updated Name"))
                .andExpect(jsonPath("$.plan").value("GROWTH")); // plan unchanged
    }

    @Test
    void updateTenant_planOnly_updatesPlan() throws Exception {
        // given
        String id = createTenant("Plan Changer", "STARTER");

        // when / then
        mockMvc.perform(patch(BASE + "/" + id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"plan":"ENTERPRISE"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.plan").value("ENTERPRISE"))
                .andExpect(jsonPath("$.name").value("Plan Changer")); // name unchanged
    }

    @Test
    void updateTenant_emptyBody_returnsUnchangedTenant() throws Exception {
        // given
        String id = createTenant("Unchanged", "GROWTH");

        // when / then
        mockMvc.perform(patch(BASE + "/" + id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Unchanged"))
                .andExpect(jsonPath("$.plan").value("GROWTH"));
    }

    @Test
    void updateTenant_blankName_doesNotUpdateName() throws Exception {
        // given
        String id = createTenant("Keep This Name", "GROWTH");

        // when / then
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
        // given
        String id = createTenant("Strict Patch", "STARTER");

        // when / then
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
        // given
        String id = createTenant("Plan Tenant", "ENTERPRISE");

        // when / then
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
}

