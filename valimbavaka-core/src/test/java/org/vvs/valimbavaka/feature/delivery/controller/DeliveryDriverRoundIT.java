package org.vvs.valimbavaka.feature.delivery.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.ResultActions;

import com.jayway.jsonpath.JsonPath;

/** LIV-02: the driver reads his round of the day, stop by stop, with what he needs at the door. */
class DeliveryDriverRoundIT extends DeliveryApiTestSupport {

    @Test
    void getOrders_driverRoundOfToday_returnsHisStopsInOrderWithContactAndAmount() throws Exception {
        // Arrange
        var driverId = createDriver();
        var otherDriverId = createDriver();
        var articleId = createArticle(uniqueName());
        var today = LocalDate.now(BUSINESS_ZONE);
        var token = adminToken();
        var first = createdOrderId(token, body(driverId, today, line(articleId, "2")));
        var second = createdOrderId(token, body(driverId, today, line(articleId, "1")));
        createdOrderId(token, body(driverId, tomorrow(), line(articleId, "1")));
        createdOrderId(token, body(otherDriverId, today, line(articleId, "1")));

        // Act
        var round = roundOf(tokenOfDriver(driverId), driverId, today);

        // Assert
        round.andExpect(status().isOk())
                .andExpect(jsonPath("$.totalCount").value(2))
                .andExpect(jsonPath("$.items[0].id").value(first.toString()))
                .andExpect(jsonPath("$.items[0].stopNumber").value(1))
                .andExpect(jsonPath("$.items[0].status").value("TO_PREPARE"))
                .andExpect(jsonPath("$.items[0].customerName").value("Rakoto Be"))
                .andExpect(jsonPath("$.items[0].address").value("Lot II J 45, rue Pasteur"))
                .andExpect(jsonPath("$.items[0].district").value("Ivandry"))
                .andExpect(jsonPath("$.items[0].customerPhone").value("034 12 345 67"))
                .andExpect(jsonPath("$.items[0].amount").value(17000.0))
                .andExpect(jsonPath("$.items[1].id").value(second.toString()))
                .andExpect(jsonPath("$.items[1].stopNumber").value(2))
                .andExpect(jsonPath("$.items[1].amount").value(8500.0));
    }

    @Test
    void getRound_ordersOfYesterday_keepsTheUnfinishedAndThoseFinishedToday() throws Exception {
        // Arrange
        var driverId = createDriver();
        var articleId = createArticle(uniqueName());
        var today = LocalDate.now(BUSINESS_ZONE);
        var token = adminToken();
        var late = createdOrderId(token, body(driverId, today, line(articleId, "1")));
        var finishedToday = createdOrderId(token, body(driverId, today, line(articleId, "1")));
        var finishedBefore = createdOrderId(token, body(driverId, today, line(articleId, "1")));
        var cancelled = createdOrderId(token, body(driverId, today, line(articleId, "1")));
        var ofToday = createdOrderId(token, body(driverId, today, line(articleId, "1")));
        moveToYesterday(late, "TO_PREPARE", "now()");
        moveToYesterday(finishedToday, "FAILED", "now()");
        moveToYesterday(finishedBefore, "FAILED", "now() - interval '2 days'");
        moveToYesterday(cancelled, "CANCELLED", "now()");

        // Act
        var round = mockMvc.perform(get(DELIVERIES + "/round")
                .param("date", today.toString())
                .header(HttpHeaders.AUTHORIZATION, bearer(tokenOfDriver(driverId))));

        // Assert
        round.andExpect(status().isOk())
                .andExpect(jsonPath("$.totalCount").value(3))
                .andExpect(jsonPath("$.items[*].id")
                        .value(containsInAnyOrder(late.toString(), finishedToday.toString(), ofToday.toString())));
    }

    @Test
    void getChecklist_ordersOfYesterday_countsTheUnfinishedAndThoseFinishedToday() throws Exception {
        // Arrange
        var driverId = createDriver();
        var articleId = createArticle(uniqueName());
        var today = LocalDate.now(BUSINESS_ZONE);
        var token = adminToken();
        var before = checklist(token, today);
        var late = createdOrderId(token, body(driverId, today, line(articleId, "1")));
        var finishedToday = createdOrderId(token, body(driverId, today, line(articleId, "1")));
        var finishedBefore = createdOrderId(token, body(driverId, today, line(articleId, "1")));
        moveToYesterday(late, "TO_PREPARE", "now()");
        moveToYesterday(finishedToday, "FAILED", "now()");
        moveToYesterday(finishedBefore, "FAILED", "now() - interval '2 days'");

        // Act
        var after = checklist(token, today);

        // Assert
        assertThat(after.total() - before.total()).isEqualTo(2);
        assertThat(after.done() - before.done()).isEqualTo(1);
    }

    @Test
    void getRound_driverAskingForAnotherDriver_onlySeesHisOwn() throws Exception {
        // Arrange
        var otherDriverId = createDriver();
        var today = LocalDate.now(BUSINESS_ZONE);
        createdOrderId(adminToken(), body(otherDriverId, today, line(createArticle(uniqueName()), "1")));

        // Act + Assert
        mockMvc.perform(get(DELIVERIES + "/round")
                        .param("driverId", otherDriverId.toString())
                        .param("date", today.toString())
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenOfDriver(createDriver()))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalCount").value(0));
    }

    @Test
    void getRound_withoutToken_returns401() throws Exception {
        mockMvc.perform(get(DELIVERIES + "/round").param("date", "2026-12-24")).andExpect(status().isUnauthorized());
    }

    @Test
    void getOrders_driverWithoutStopToday_returnsAnEmptyRound() throws Exception {
        // Arrange
        var driverId = createDriver();
        var today = LocalDate.now(BUSINESS_ZONE);

        // Act
        var round = roundOf(tokenOfDriver(driverId), driverId, today);

        // Assert
        round.andExpect(status().isOk())
                .andExpect(jsonPath("$.totalCount").value(0))
                .andExpect(jsonPath("$.items").isEmpty());
    }

    @Test
    void getOrders_driverRoundWithoutToken_returns401() throws Exception {
        mockMvc.perform(get(DELIVERIES)
                        .param("date", LocalDate.now(BUSINESS_ZONE).toString()))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
    }

    @Test
    void getOrders_driverRoundSortedOutsideTheWhitelist_stillReturnsHisStops() throws Exception {
        // Arrange
        var driverId = createDriver();
        var today = LocalDate.now(BUSINESS_ZONE);
        createdOrderId(adminToken(), body(driverId, today, line(createArticle(uniqueName()), "1")));

        // Act + Assert
        mockMvc.perform(get(DELIVERIES)
                        .param("driverId", driverId.toString())
                        .param("date", today.toString())
                        .param("sortBy", "customerPhone")
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenOfDriver(driverId))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalCount").value(1));
    }

    /** {@code updatedAt} is a constant SQL expression of the test, never a value received. */
    private Deliveries checklist(String token, LocalDate day) throws Exception {
        var json = mockMvc.perform(get("/api/v1/days/closing/checklist")
                        .param("date", day.toString())
                        .header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
        return new Deliveries(
                JsonPath.<Number>read(json, "$.deliveriesDone").longValue(),
                JsonPath.<Number>read(json, "$.deliveriesTotal").longValue());
    }

    private record Deliveries(long done, long total) {}

    private void moveToYesterday(UUID orderId, String status, String updatedAt) {
        jdbcTemplate.update(
                "update delivery_orders set scheduled_date = scheduled_date - 1, status = ?, "
                        + "failure_reason = 'ABSENT', "
                        + "updated_at = " + updatedAt + " where id = ?",
                status,
                orderId);
    }

    /** Request of the round page: own driver id, the day, one page of 100 stops in stop order. */
    private ResultActions roundOf(String token, UUID driverId, LocalDate day) throws Exception {
        return mockMvc.perform(get(DELIVERIES)
                .param("driverId", driverId.toString())
                .param("date", day.toString())
                .param("page", "1")
                .param("size", "100")
                .param("sortBy", "stopNumber")
                .param("sortDirection", "ASC")
                .header(HttpHeaders.AUTHORIZATION, bearer(token)));
    }
}
