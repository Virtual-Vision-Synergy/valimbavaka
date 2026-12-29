package org.vvs.valimbavaka.feature.backup.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.ResultActions;

import org.vvs.valimbavaka.feature.stock.controller.StockApiTestSupport;
import org.vvs.valimbavaka.feature.user.domain.RoleName;

/** SYS-20: only the administrator reads the state of the backups. */
class BackupStatusIT extends StockApiTestSupport {

    private static final String BACKUP_STATUS = "/api/v1/backups/status";

    @Test
    void getStatus_admin_returnsNoWarningWhenNothingIsWatched() throws Exception {
        getStatus(adminToken())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.backupLate").value(false))
                .andExpect(jsonPath("$.copyLate").value(false));
    }

    @Test
    void getStatus_noToken_returns401() throws Exception {
        mockMvc.perform(get(BACKUP_STATUS)).andExpect(status().isUnauthorized());
    }

    @Test
    void getStatus_seller_returns403() throws Exception {
        getStatus(tokenOf(RoleName.SELLER)).andExpect(status().isForbidden());
    }

    private ResultActions getStatus(String token) throws Exception {
        return mockMvc.perform(get(BACKUP_STATUS).header(HttpHeaders.AUTHORIZATION, bearer(token)));
    }
}
