package org.vvs.valimbavaka.feature.commission.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.ResultActions;

import org.vvs.valimbavaka.feature.stock.controller.StockApiTestSupport;
import org.vvs.valimbavaka.feature.user.domain.RoleName;

/**
 * COM-08: the commissions validated, then cancelled with their sale, are listed until the administrator settles them.
 * The rows are written directly: the way a sale leads to them is covered by {@code CommissionValidationIT}.
 */
class CommissionRecoveryIT extends StockApiTestSupport {

    private static final String COMMISSIONS = "/api/v1/commissions";
    private static final String TO_RECOVER = COMMISSIONS + "/to-recover";

    /** The database is shared: the list has no filter, so the rows of the other test classes would appear in it. */
    @BeforeEach
    void removeTheCommissions() {
        jdbcTemplate.update("delete from commissions");
    }

    @Test
    void getToRecover_everyStatus_listsOnlyTheValidatedThenCancelledOfAnyMonth() throws Exception {
        // Arrange
        insert("VTE-9001", "CANCELLED", true, "1300", "2026-01-05");
        insert("VTE-9002", "CANCELLED", false, "1300", "2026-12-05");
        insert("VTE-9003", "VALIDATED", true, "1300", "2026-12-05");
        insert("VTE-9004", "CALCULATED", false, "1300", "2026-12-05");
        insert("VTE-9005", "CANCELLED", true, "0", "2026-12-05");

        // Act + Assert
        toRecover(adminToken())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalCount").value(1))
                .andExpect(jsonPath("$.items[0].sourceNumber").value("VTE-9001"))
                .andExpect(jsonPath("$.items[0].amount").value(1300.0));
    }

    @Test
    void settle_commissionToRecover_leavesTheListAndIsJournaled() throws Exception {
        // Arrange
        var id = insert("VTE-9001", "CANCELLED", true, "1300", "2026-12-05");

        // Act
        settle(adminToken(), id).andExpect(status().isOk());

        // Assert
        toRecover(adminToken()).andExpect(jsonPath("$.totalCount").value(0));
        var entries = jdbcTemplate.queryForObject(
                "select count(*) from journal_entries where resource_id = ? and action = 'UPDATE' "
                        + "and description like 'Commission à récupérer réglée : VTE-9001%'",
                Integer.class, id);
        assertThat(entries).isEqualTo(1);
    }

    @Test
    void settle_twiceOrNotToRecoverOrUnknown_returns409Or404() throws Exception {
        // Arrange
        var token = adminToken();
        var settled = insert("VTE-9001", "CANCELLED", true, "1300", "2026-12-05");
        var stillDue = insert("VTE-9002", "VALIDATED", true, "1300", "2026-12-05");
        settle(token, settled).andExpect(status().isOk());

        // Act + Assert
        settle(token, settled)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CONFLICT"));
        settle(token, stillDue).andExpect(status().isConflict());
        settle(token, UUID.randomUUID()).andExpect(status().isNotFound());
    }

    @Test
    void recovery_withoutTokenOrNotAdministrator_returns401Or403AndSettlesNothing() throws Exception {
        // Arrange
        var id = insert("VTE-9001", "CANCELLED", true, "1300", "2026-12-05");

        // Act + Assert
        mockMvc.perform(get(TO_RECOVER)).andExpect(status().isUnauthorized());
        mockMvc.perform(post(COMMISSIONS + "/" + id + "/settlement")).andExpect(status().isUnauthorized());
        for (var role : new RoleName[] {RoleName.SELLER, RoleName.DELIVERY_DRIVER}) {
            var token = tokenOf(role);
            toRecover(token).andExpect(status().isForbidden());
            settle(token, id).andExpect(status().isForbidden());
        }
        toRecover(adminToken()).andExpect(jsonPath("$.totalCount").value(1));
    }

    private ResultActions toRecover(String token) throws Exception {
        return mockMvc.perform(get(TO_RECOVER).header(HttpHeaders.AUTHORIZATION, bearer(token)));
    }

    private ResultActions settle(String token, UUID id) throws Exception {
        return mockMvc.perform(
                post(COMMISSIONS + "/" + id + "/settlement").header(HttpHeaders.AUTHORIZATION, bearer(token)));
    }

    private UUID insert(String number, String status, boolean validated, String amount, String day) {
        var id = UUID.randomUUID();
        jdbcTemplate.update(
                "insert into commissions (id, source_type, source_id, source_number, seller_id, seller_name, "
                        + "sales_channel_id, business_date, revenue, base_amount, calculation_base, rate, "
                        + "rate_source, amount, status, validated_at, created_at, updated_at) "
                        + "select ?, 'SALE', gen_random_uuid(), ?, (select id from users limit 1), 'Miora Rakoto', "
                        + "(select id from sales_channels limit 1), cast(? as date), 26000, 26000, 'REVENUE', 5, "
                        + "'SELLER', cast(? as numeric), ?, case when ? then now() end, now(), now()",
                id,
                number,
                day,
                amount,
                status,
                validated);
        return id;
    }
}
