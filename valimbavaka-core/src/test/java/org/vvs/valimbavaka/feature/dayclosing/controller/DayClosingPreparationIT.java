package org.vvs.valimbavaka.feature.dayclosing.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

import com.jayway.jsonpath.JsonPath;

import org.vvs.valimbavaka.feature.stock.controller.StockApiTestSupport;
import org.vvs.valimbavaka.feature.user.domain.RoleName;

/** DEP-04: the seller prepares the cash of the owner, the administrator confirms it. Each test removes its rows. */
class DayClosingPreparationIT extends StockApiTestSupport {

    private static final String CASH = "/api/v1/days/closing/cash";
    private static final String PREPARATIONS = CASH + "/preparations";
    private static final String WITHDRAWALS = "/api/v1/withdrawals";
    private static final LocalDate TODAY = LocalDate.now(ZoneId.of("Indian/Antananarivo"));

    /** Only the day added by the test is removed: the days of the other tests may hold sales. */
    private final UUID yesterdayId = UUID.randomUUID();

    private final UUID dayBeforeId = UUID.randomUUID();

    private String admin;
    private String seller;

    @BeforeEach
    void openToday() throws Exception {
        closeTheOlderDays();
        admin = bearer(adminToken());
        seller = bearer(tokenOf(RoleName.SELLER));
        var status = send("/api/v1/days", admin, "{\"lines\":[]}")
                .andReturn()
                .getResponse()
                .getStatus();
        assertThat(status).isIn(201, 409);
    }

    @AfterEach
    void removeTheRows() {
        jdbcTemplate.update("delete from closing_gaps");
        jdbcTemplate.update("delete from withdrawals");
        jdbcTemplate.update("delete from day_closing_cash");
        jdbcTemplate.update("delete from business_days where id in (?, ?)", yesterdayId, dayBeforeId);
        jdbcTemplate.update("update business_days set status = 'OPEN' where business_date = ?", TODAY);
    }

    @Test
    void preparations_withoutToken_return401() throws Exception {
        mockMvc.perform(post(PREPARATIONS)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body("9000", "7000")))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(post(cancellation())).andExpect(status().isUnauthorized());
    }

    @Test
    void preparations_deliveryDriver_return403() throws Exception {
        var driver = bearer(tokenOf(RoleName.DELIVERY_DRIVER));
        send(PREPARATIONS, driver, body("9000", "7000")).andExpect(status().isForbidden());
        send(cancellation(), driver, "").andExpect(status().isForbidden());
    }

    @Test
    void prepare_seller_putsTheCashAsideAndKeepsTheCount() throws Exception {
        // Arrange
        var expected = amount("expected");

        // Act
        send(PREPARATIONS, seller, body("9000", "7000")).andExpect(status().isCreated());

        // Assert
        assertThat(amount("expected")).isEqualByComparingTo(expected);
        assertThat(amount("counted")).isEqualByComparingTo("9000");
        assertThat(amount("prepared")).isEqualByComparingTo("7000");
        assertThat(amount("floatLeft")).isEqualByComparingTo("2000");
        assertThat(JsonPath.<String>read(preparation(), "$.status")).isEqualTo("PREPARED");
        var pending = mockMvc.perform(get(WITHDRAWALS + "/summary?from=%s&to=%s".formatted(TODAY, TODAY))
                .header(HttpHeaders.AUTHORIZATION, admin));
        pending.andExpect(jsonPath("$.count").value(0))
                .andExpect(jsonPath("$.pendingCount").value(1))
                .andExpect(jsonPath("$.pendingTotal").value(7000.0));
    }

    @Test
    void prepare_invalidAmount_returns422AndSavesNothing() throws Exception {
        for (var content : List.of(
                body("9000", "9000.01"),
                body("9000", "0"),
                body("9000", "-1"),
                body("9000", "null"),
                body("null", "1"),
                "{\"amount\":1}")) {
            send(PREPARATIONS, seller, content)
                    .andExpect(status().isUnprocessableContent())
                    .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
        }
        assertThat(line().get("counted")).isNull();
    }

    @Test
    void prepare_twice_returns409() throws Exception {
        send(PREPARATIONS, seller, body("9000", "9000")).andExpect(status().isCreated());

        send(PREPARATIONS, seller, body("9000", "10")).andExpect(status().isConflict());
        assertThat(amount("prepared")).isEqualByComparingTo("9000");
    }

    @Test
    void prepare_dayClosed_returns409() throws Exception {
        jdbcTemplate.update("update business_days set status = 'CLOSED' where business_date = ?", TODAY);

        send(PREPARATIONS, seller, body("9000", "7000")).andExpect(status().isConflict());
    }

    @Test
    void saveCash_countWithoutThePreparedCash_returns422() throws Exception {
        // Arrange
        send(PREPARATIONS, seller, body("9000", "7000")).andExpect(status().isCreated());

        // Act + Assert
        mockMvc.perform(put(CASH)
                        .header(HttpHeaders.AUTHORIZATION, seller)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"counts\":[%s]}".formatted(count("2000"))))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.detail").value(containsString("argent préparé")));
    }

    @Test
    void cancel_seller_putsTheCashBackOnceAndMayPrepareAgain() throws Exception {
        // Arrange
        send(PREPARATIONS, seller, body("9000", "7000")).andExpect(status().isCreated());

        // Act
        send(cancellation(), seller, "").andExpect(status().isOk());

        // Assert
        assertThat(amount("counted")).isEqualByComparingTo("9000");
        assertThat(amount("floatLeft")).isEqualByComparingTo("9000");
        send(cancellation(), seller, "").andExpect(status().isNotFound());
        send(PREPARATIONS, seller, body("9000", "8000")).andExpect(status().isCreated());
    }

    @Test
    void confirm_lessThanPrepared_isAGapInTheNameOfTheSeller() throws Exception {
        // Arrange
        send(PREPARATIONS, seller, body("9000", "7000")).andExpect(status().isCreated());
        var id = JsonPath.<String>read(preparation(), "$.id");

        // Act
        send(confirmation(id), admin, "{\"received\":-1,\"beneficiary\":\"Le chef\"}")
                .andExpect(status().isUnprocessableContent());
        send(confirmation(id), seller, received("6500")).andExpect(status().isForbidden());
        send(confirmation(id), admin, received("6500"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("VALIDATED"))
                .andExpect(jsonPath("$.receivedAmount").value(6500));

        // Assert
        send(confirmation(id), admin, received("6500")).andExpect(status().isConflict());
        send(cancellation(), seller, "").andExpect(status().isConflict());
        assertThat(amount("prepared")).isEqualByComparingTo("7000");
        mockMvc.perform(get("/api/v1/days/closing/gaps?status=TO_REVIEW").header(HttpHeaders.AUTHORIZATION, admin))
                .andExpect(jsonPath("$.totalCount").value(1))
                .andExpect(jsonPath("$.items[0].handOver").value(true))
                .andExpect(jsonPath("$.items[0].value").value(-500));
    }

    @Test
    void cancelWithdrawal_preparedYesterday_comesBackInTheTillOfToday() throws Exception {
        // Arrange: yesterday was locked with 9 000 counted and 7 000 prepared
        send(PREPARATIONS, seller, body("9000", "7000")).andExpect(status().isCreated());
        var id = JsonPath.<String>read(preparation(), "$.id");
        jdbcTemplate.update("delete from day_closing_cash");
        var before = amount("expected");
        moveThePreparationToYesterday();
        assertThat(amount("openingFloat")).isEqualByComparingTo("2000");
        assertThat(amount("carriedOver")).isEqualByComparingTo("0");

        // Act
        send(WITHDRAWALS + "/" + id + "/cancellation", admin, "{\"reason\":\"le chef ne passe pas\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.returnedOn").value(TODAY.toString()));

        // Assert
        assertThat(amount("returned")).isEqualByComparingTo("7000");
        assertThat(amount("expected").subtract(before)).isEqualByComparingTo("9000");
    }

    @Test
    void getCash_nothingPreparedYesterday_suggestsTheFloatOfTheLastPreparation() throws Exception {
        // Arrange: 2 000 kept two days ago, then the whole till stayed yesterday
        jdbcTemplate.update("delete from day_closing_cash");
        assertThat(line().get("suggestedFloat")).isNull();
        closeDay(dayBeforeId, TODAY.minusDays(2), "2000", "7000");
        closeDay(yesterdayId, TODAY.minusDays(1), "9000", "0");

        // Act + Assert
        assertThat(amount("openingFloat")).isEqualByComparingTo("9000");
        assertThat(amount("suggestedFloat")).isEqualByComparingTo("2000");
    }

    private void moveThePreparationToYesterday() {
        closeDay(yesterdayId, TODAY.minusDays(1), "2000", "7000");
        jdbcTemplate.update("update withdrawals set business_date = ?", TODAY.minusDays(1));
    }

    private void closeDay(UUID id, LocalDate date, String floatLeft, String prepared) {
        jdbcTemplate.update("""
                insert into business_days (id, business_date, status, created_at, updated_at, version)
                values (?, ?, 'CLOSED', now(), now(), 0)
                on conflict (business_date) do update set status = 'CLOSED'
                """, id, date);
        jdbcTemplate.update(
                """
                insert into day_closing_cash (id, business_day_id, location_id, expected_amount, other_methods_amount,
                    counted_amount, float_left_amount, prepared_amount, counted_at, created_at, updated_at)
                select gen_random_uuid(), id, ?, 9000, 0, 9000, ?, ?, ?, now(), now()
                from business_days where business_date = ?
                """,
                location("STORE"),
                new BigDecimal(floatLeft),
                new BigDecimal(prepared),
                Timestamp.valueOf(date.atTime(18, 0)),
                date);
    }

    private String cancellation() {
        return PREPARATIONS + "/" + location("STORE") + "/cancellation";
    }

    private static String confirmation(String id) {
        return WITHDRAWALS + "/" + id + "/confirmation";
    }

    private static String received(String amount) {
        return "{\"received\":%s,\"beneficiary\":\"Le chef\"}".formatted(amount);
    }

    private String body(String counted, String amount) {
        return "{\"count\":%s,\"amount\":%s}".formatted(count(counted), amount);
    }

    private String count(String counted) {
        return "{\"locationId\":\"%s\",\"counted\":%s,\"note\":\"essai\"}".formatted(location("STORE"), counted);
    }

    private ResultActions send(String url, String token, String json) throws Exception {
        return mockMvc.perform(post(url)
                .header(HttpHeaders.AUTHORIZATION, token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(json));
    }

    private Object preparation() throws Exception {
        return line().get("preparation");
    }

    private BigDecimal amount(String field) throws Exception {
        return new BigDecimal(String.valueOf(line().get(field)));
    }

    private Map<String, Object> line() throws Exception {
        var json = mockMvc.perform(get(CASH).header(HttpHeaders.AUTHORIZATION, admin))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
        List<Map<String, Object>> lines = JsonPath.read(json, "$.locations[?(@.code=='STORE')]");
        return lines.getFirst();
    }
}
