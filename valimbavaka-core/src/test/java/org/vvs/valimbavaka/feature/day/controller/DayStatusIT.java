package org.vvs.valimbavaka.feature.day.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

import org.vvs.valimbavaka.feature.stock.controller.StockApiTestSupport;
import org.vvs.valimbavaka.feature.user.domain.RoleName;

/** SRV-06: light status of the day, read by the notification bell every five minutes. */
class DayStatusIT extends StockApiTestSupport {

    private static final String DAY_STATUS = "/api/v1/days/status";

    @BeforeEach
    void forgetTheDays() {
        BusinessDayTestData.forgetTheDays(jdbcTemplate);
    }

    @Test
    void getStatus_noDayYet_returnsNullStatuses() throws Exception {
        getStatus(adminToken())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.businessDate").isNotEmpty())
                .andExpect(jsonPath("$.status").isEmpty())
                .andExpect(jsonPath("$.previousDay").isEmpty());
    }

    @Test
    void getStatus_openedToday_returnsItWithoutTheGrid() throws Exception {
        // Arrange
        mockMvc.perform(post("/api/v1/days")
                        .header(HttpHeaders.AUTHORIZATION, bearer(adminToken()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"lines\":[]}"))
                .andExpect(status().isCreated());

        // Act + Assert
        getStatus(tokenOf(RoleName.SELLER))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("OPEN"))
                .andExpect(jsonPath("$.lines").doesNotExist());
    }

    @Test
    void getStatus_noToken_returns401() throws Exception {
        mockMvc.perform(get(DAY_STATUS)).andExpect(status().isUnauthorized());
    }

    @Test
    void getStatus_driver_returns403() throws Exception {
        getStatus(tokenOf(RoleName.DELIVERY_DRIVER)).andExpect(status().isForbidden());
    }

    private ResultActions getStatus(String token) throws Exception {
        return mockMvc.perform(get(DAY_STATUS).header(HttpHeaders.AUTHORIZATION, bearer(token)));
    }
}
