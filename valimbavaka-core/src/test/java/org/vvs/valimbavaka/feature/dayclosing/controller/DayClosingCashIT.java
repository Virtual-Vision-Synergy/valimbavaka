package org.vvs.valimbavaka.feature.dayclosing.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.support.TransactionTemplate;

import com.jayway.jsonpath.JsonPath;

import org.vvs.valimbavaka.feature.sale.domain.PaymentMethod;
import org.vvs.valimbavaka.feature.sale.domain.PricedSaleLine;
import org.vvs.valimbavaka.feature.sale.domain.Sale;
import org.vvs.valimbavaka.feature.sale.domain.SaleHeader;
import org.vvs.valimbavaka.feature.sale.domain.SalePayment;
import org.vvs.valimbavaka.feature.sale.repository.SaleRepository;
import org.vvs.valimbavaka.feature.stock.controller.StockApiTestSupport;
import org.vvs.valimbavaka.feature.stock.domain.StockMovementCommand;
import org.vvs.valimbavaka.feature.stock.domain.StockMovementType;
import org.vvs.valimbavaka.feature.user.domain.RoleName;
import org.vvs.valimbavaka.shared.text.FrenchNumbers;

/**
 * JR-06: evening cash of today, administrator only. The database is shared with the other test classes, which may have
 * sold today: the amounts are compared before and after. Each test removes its cash lines and its
 * sales, and reopens the day.
 */
class DayClosingCashIT extends StockApiTestSupport {

    private static final String CLOSING = "/api/v1/days/closing";
    private static final String COUNTS = "/api/v1/days/closing/counts";
    private static final String CASH = "/api/v1/days/closing/cash";
    private static final String CHECKLIST = "/api/v1/days/closing/checklist";
    private static final String LOCK = "/api/v1/days/closing/lock";
    private static final LocalDate TODAY = LocalDate.now(ZoneId.of("Indian/Antananarivo"));

    @Autowired
    private SaleRepository saleRepository;

    @Autowired
    private TransactionTemplate transactionTemplate;

    private String token;

    @BeforeEach
    void openToday() throws Exception {
        token = bearer(adminToken());
        var status = mockMvc.perform(post("/api/v1/days")
                        .header(HttpHeaders.AUTHORIZATION, token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"lines\":[]}"))
                .andReturn()
                .getResponse()
                .getStatus();
        assertThat(status).isIn(201, 409);
    }

    @AfterEach
    void reopenTodayAndRemoveTheCash() {
        jdbcTemplate.update("update business_days set status = 'OPEN' where status = 'CLOSED'");
        jdbcTemplate.update("delete from closing_gaps");
        jdbcTemplate.update("delete from day_closing_counts");
        jdbcTemplate.update("delete from day_closing_cash");
        jdbcTemplate.update("delete from sale_lines where sale_id in (select id from sales where number like 'T-%')");
        jdbcTemplate.update(
                "delete from sale_payments where sale_id in (select id from sales where number like 'T-%')");
        jdbcTemplate.update("delete from sales where number like 'T-%'");
    }

    @Test
    void cashAndChecklist_withoutToken_return401() throws Exception {
        for (var url : List.of(CASH, CHECKLIST)) {
            mockMvc.perform(get(url))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
        }
        mockMvc.perform(put(CASH).contentType(MediaType.APPLICATION_JSON).content(body(count("STORE", "1"))))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void cashAndChecklist_deliveryDriver_return403() throws Exception {
        var other = bearer(tokenOf(RoleName.DELIVERY_DRIVER));
        for (var url : List.of(CASH, CHECKLIST)) {
            mockMvc.perform(get(url).header(HttpHeaders.AUTHORIZATION, other))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value("FORBIDDEN"));
        }
        mockMvc.perform(put(CASH)
                        .header(HttpHeaders.AUTHORIZATION, other)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(count("STORE", "1"))))
                .andExpect(status().isForbidden());
    }

    @Test
    void getCash_salesOfTheDay_splitsTheCashFromTheOtherMethods() throws Exception {
        // Arrange
        var before = cashOf("STORE");

        // Act
        sell("STORE", PaymentMethod.CASH, TODAY, "10000");
        sell("STORE", PaymentMethod.MVOLA, TODAY, "4000");
        sell("STORE", PaymentMethod.ORANGE_MONEY, TODAY, "2000");
        sell("STORE", PaymentMethod.CARD, TODAY, "1000");
        var after = cashOf("STORE");

        // Assert
        assertThat(added(before, after, "expected")).isEqualByComparingTo("10000");
        assertThat(added(before, after, "otherMethods")).isEqualByComparingTo("7000");
        assertThat(after.get("counted")).isNull();
        assertThat(after.get("gap")).isNull();
    }

    @Test
    void getCash_salesAndExpenses_givesWhatTheDayLeavesWhateverTheMethods() throws Exception {
        // Arrange
        Map<String, Object> before = JsonPath.read(read(CASH), "$");

        // Act : 14 000 de ventes, 3 000 de dépenses dont 1 000 en MVola
        sell("STORE", PaymentMethod.CASH, TODAY, "10000");
        sell("STORE", PaymentMethod.MVOLA, TODAY, "4000");
        spend("CASH", "2000");
        spend("MVOLA", "1000");
        Map<String, Object> after = JsonPath.read(read(CASH), "$");

        // Assert
        assertThat(added(before, after, "salesTotal")).isEqualByComparingTo("14000");
        assertThat(added(before, after, "expensesTotal")).isEqualByComparingTo("3000");
        assertThat(added(before, after, "netTotal")).isEqualByComparingTo("11000");
    }

    private void spend(String method, String amount) throws Exception {
        var body = """
                {"category":"MEAL","amount":%s,"paymentMethod":"%s","stockLocationId":"%s","reason":"Repas"}
                """.formatted(amount, method, location("STORE"));
        mockMvc.perform(post("/api/v1/expenses")
                        .header(HttpHeaders.AUTHORIZATION, token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated());
    }

    @Test
    void getCash_saleSharedBetweenTwoMethods_countsEachPartOnItsOwnSide() throws Exception {
        // Arrange
        var before = cashOf("STORE");

        // Act
        sell(
                "STORE",
                PaymentMethod.CASH,
                TODAY,
                "80000",
                new SalePayment(PaymentMethod.MVOLA, new BigDecimal("30000")));
        var after = cashOf("STORE");

        // Assert
        assertThat(added(before, after, "expected")).isEqualByComparingTo("50000");
        assertThat(added(before, after, "otherMethods")).isEqualByComparingTo("30000");
    }

    @Test
    void getCash_paymentOnDelivery_isExpectedCashOfTheDeliveryLocation() throws Exception {
        // Arrange
        var before = cashOf("DELIVERY");

        // Act
        sell("DELIVERY", PaymentMethod.ON_DELIVERY, TODAY, "8500");

        // Assert
        assertThat(added(before, cashOf("DELIVERY"), "expected")).isEqualByComparingTo("8500");
    }

    @Test
    void getCash_saleCancelledTheSameDay_doesNotCount() throws Exception {
        // Arrange
        var before = cashOf("STORE");
        var saleId = sell("STORE", PaymentMethod.CASH, TODAY, "10000");

        // Act
        transactionTemplate.executeWithoutResult(
                tx -> saleRepository.findById(saleId).orElseThrow().cancel());

        // Assert
        assertThat(added(before, cashOf("STORE"), "expected")).isEqualByComparingTo("0");
    }

    @Test
    void getCash_yesterdaysSalesReversedToday_areTakenOffTheirOwnMethod() throws Exception {
        // Arrange
        var before = cashOf("STORE");
        var cash = sell("STORE", PaymentMethod.CASH, TODAY.minusDays(1), "3000");
        var mvola = sell("STORE", PaymentMethod.MVOLA, TODAY.minusDays(1), "1200");

        // Act
        transactionTemplate.executeWithoutResult(tx -> {
            saleRepository.findById(cash).orElseThrow().reverse(TODAY);
            saleRepository.findById(mvola).orElseThrow().reverse(TODAY);
        });
        var after = cashOf("STORE");

        // Assert
        assertThat(added(before, after, "expected")).isEqualByComparingTo("-3000");
        assertThat(added(before, after, "otherMethods")).isEqualByComparingTo("-1200");
    }

    @Test
    void getClosing_yesterdaysSaleReversedToday_countsTheArticlesAsReturnedToday() throws Exception {
        // Arrange: a sale of yesterday, the articles come back today
        var articleId = createArticle(uniqueName());
        var saleId = sell("STORE", PaymentMethod.CASH, TODAY.minusDays(1), "8500");

        // Act
        transactionTemplate.executeWithoutResult(tx -> {
            saleRepository.findById(saleId).orElseThrow().reverse(TODAY);
            stockMovementService.recordAll(List.of(new StockMovementCommand(
                    articleId, location("STORE"), StockMovementType.RETURN, new BigDecimal("3"), saleId)));
        });

        // Assert
        var path = "$.locations[?(@.code=='STORE')].lines[?(@.articleId=='%s')]".formatted(articleId);
        List<Map<String, Object>> lines = JsonPath.read(read(CLOSING), path);
        assertThat(lines).hasSize(1);
        var line = lines.getFirst();
        assertThat(amount(line, "returned")).isEqualByComparingTo("3");
        assertThat(amount(line, "sold")).isEqualByComparingTo("0");
        assertThat(amount(line, "theoretical")).isEqualByComparingTo("3");
    }

    @Test
    void saveCash_countedAmount_isSavedWithItsAuthorTheGapAndOneJournalLine() throws Exception {
        // Arrange
        sell("STORE", PaymentMethod.CASH, TODAY, "10000");
        var expected = amount(cashOf("STORE"), "expected");
        var counted = expected.max(BigDecimal.ZERO).add(new BigDecimal("500.50"));

        // Act
        save(body(count("STORE", counted.toPlainString()))).andExpect(status().isOk());
        save(body(count("STORE", counted.toPlainString()))).andExpect(status().isOk());

        // Assert
        var line = cashOf("STORE");
        assertThat(amount(line, "counted")).isEqualByComparingTo(counted);
        assertThat(amount(line, "gap")).isEqualByComparingTo(counted.subtract(expected));
        assertThat(line.get("countedAt")).isNotNull();
        var author = jdbcTemplate.queryForObject(
                "select u.email from day_closing_cash c join users u on u.id = c.counted_by", String.class);
        assertThat(author).isEqualTo(ADMIN_EMAIL);
        var traces = jdbcTemplate.queryForObject(
                "select count(*) from journal_entries where resource_type = 'BUSINESS_DAY' "
                        + "and description like 'Comptage de caisse du %' and description like ?",
                Integer.class, "%Boutique " + FrenchNumbers.amount(counted) + " Ar%");
        assertThat(traces).isEqualTo(1);
    }

    @Test
    void saveCash_oneLocation_keepsTheCountOfTheOthers() throws Exception {
        // Arrange
        save(body(count("DELIVERY", "0"))).andExpect(status().isOk());

        // Act
        save(body(count("STORE", "100"))).andExpect(status().isOk());

        // Assert
        assertThat(amount(cashOf("DELIVERY"), "counted")).isEqualByComparingTo("0");
        assertThat(cashOf("TRADE_SHOW").get("counted")).isNull();
    }

    @Test
    void saveCash_invalidAmountOrDuplicateOrEmpty_returns422() throws Exception {
        var invalid = List.of(
                body(count("STORE", "-1")),
                body(count("STORE", "10.005")),
                body(count("STORE", "null")),
                body(count("STORE", "100", "100.01")),
                body(count("STORE", "100", "-1")),
                body(count("STORE", "1"), count("STORE", "2")),
                body());
        for (var content : invalid) {
            save(content)
                    .andExpect(status().isUnprocessableContent())
                    .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
        }
    }

    @Test
    void getCash_cashLeftByTheLastClosing_startsTheNextDayInItsOwnTillOnly() throws Exception {
        // Arrange: the closing of the evening before leaves 50 000 in the store
        var store = cashOf("STORE");
        var delivery = cashOf("DELIVERY");
        var dayId = UUID.randomUUID();
        jdbcTemplate.update(
                "insert into business_days (id, business_date, status, created_at, updated_at, version) "
                        + "values (?, ?, 'CLOSED', now(), now(), 0)",
                dayId,
                TODAY.minusDays(1));
        jdbcTemplate.update(
                "insert into day_closing_cash (id, business_day_id, location_id, expected_amount, "
                        + "other_methods_amount, counted_amount, float_left_amount, counted_at, created_at, updated_at)"
                        + " values (?, ?, ?, 90000, 0, 90000, 50000, now(), now(), now())",
                UUID.randomUUID(),
                dayId,
                location("STORE"));
        try {
            // Act
            var after = cashOf("STORE");

            // Assert
            assertThat(amount(after, "openingFloat")).isEqualByComparingTo("50000");
            assertThat(added(store, after, "expected")).isEqualByComparingTo("50000");
            assertThat(added(delivery, cashOf("DELIVERY"), "expected")).isEqualByComparingTo("0");
        } finally {
            jdbcTemplate.update("delete from day_closing_cash where business_day_id = ?", dayId);
            jdbcTemplate.update("delete from business_days where id = ?", dayId);
        }
    }

    @Test
    void lock_floatKept_leavesTheRestToHandOver() throws Exception {
        // Arrange
        countEveryStockLine();
        save(body(count("STORE", "9000", "2000"), count("DELIVERY", "0"), count("TRADE_SHOW", "0")))
                .andExpect(status().isOk());

        // Act
        lock().andExpect(status().isOk());

        // Assert
        var store = cashOf("STORE");
        assertThat(amount(store, "counted")).isEqualByComparingTo("9000");
        assertThat(amount(store, "floatLeft")).isEqualByComparingTo("2000");
        assertThat(amount(store, "toHandOver")).isEqualByComparingTo("7000");
    }

    @Test
    void getCash_restNotHandedOverYesterday_startsTheDayWithTheFloatAndTheRest() throws Exception {
        // Arrange: yesterday kept 50 000 and still had 300 000 to hand over
        var before = cashOf("STORE");
        var dayId = UUID.randomUUID();
        jdbcTemplate.update(
                "insert into business_days (id, business_date, status, created_at, updated_at, version) "
                        + "values (?, ?, 'CLOSED', now(), now(), 0)",
                dayId,
                TODAY.minusDays(1));
        jdbcTemplate.update(
                "insert into day_closing_cash (id, business_day_id, location_id, expected_amount, "
                        + "other_methods_amount, counted_amount, float_left_amount, to_hand_over_amount, counted_at, "
                        + "created_at, updated_at) values (?, ?, ?, 350000, 0, 350000, 50000, 300000, now(), now(), now())",
                UUID.randomUUID(),
                dayId,
                location("STORE"));
        try {
            // Act
            var after = cashOf("STORE");

            // Assert
            assertThat(amount(after, "openingFloat")).isEqualByComparingTo("350000");
            assertThat(amount(after, "carriedOver")).isEqualByComparingTo("300000");
            assertThat(added(before, after, "expected")).isEqualByComparingTo("350000");
        } finally {
            jdbcTemplate.update("delete from day_closing_cash where business_day_id = ?", dayId);
            jdbcTemplate.update("delete from business_days where id = ?", dayId);
        }
    }

    @Test
    void lock_countedCash_staysInTheTillOfTheClosedDay() throws Exception {
        // Arrange
        countEveryStockLine();
        save(body(count("STORE", "9000"), count("DELIVERY", "0"), count("TRADE_SHOW", "0")))
                .andExpect(status().isOk());

        // Act
        lock().andExpect(status().isOk());

        // Assert
        assertThat(amount(cashOf("STORE"), "floatLeft")).isEqualByComparingTo("9000");
    }

    @Test
    void saveCash_warehouse_returns404() throws Exception {
        save(body(count("WAREHOUSE", "1")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
    }

    @Test
    void cash_dayNotOpened_returns409() throws Exception {
        jdbcTemplate.update("update business_days set business_date = business_date - 400");
        try {
            mockMvc.perform(get(CASH).header(HttpHeaders.AUTHORIZATION, token)).andExpect(status().isConflict());
            save(body(count("STORE", "1"))).andExpect(status().isConflict());
        } finally {
            jdbcTemplate.update("update business_days set business_date = business_date + 400");
        }
    }

    @Test
    void lock_expectedCashNotCounted_returns422NamingTheLocationAndLeavesTheDayOpen() throws Exception {
        // Arrange
        sell("DELIVERY", PaymentMethod.ON_DELIVERY, TODAY, "8500");
        countEveryStockLine();

        // Act + Assert
        lock().andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.detail").value(containsString("Livraison")));
        mockMvc.perform(get(CASH).header(HttpHeaders.AUTHORIZATION, token))
                .andExpect(jsonPath("$.status").value("OPEN"));
    }

    @Test
    void lock_cashCounted_freezesTheExpectedCashAndRefusesANewCount() throws Exception {
        // Arrange
        sell("STORE", PaymentMethod.CASH, TODAY, "10000");
        countEveryStockLine();
        save(body(count("STORE", "9000"), count("DELIVERY", "0"), count("TRADE_SHOW", "0")))
                .andExpect(status().isOk());
        var expected = amount(cashOf("STORE"), "expected");

        // Act
        lock().andExpect(status().isOk());
        sell("STORE", PaymentMethod.CASH, TODAY, "777");

        // Assert: the sale written behind the lock does not move the frozen amount
        var frozen = cashOf("STORE");
        assertThat(amount(frozen, "expected")).isEqualByComparingTo(expected);
        assertThat(amount(frozen, "counted")).isEqualByComparingTo("9000");
        save(body(count("STORE", "1")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value(containsString("déjà clôturée")));
        var traces = jdbcTemplate.queryForObject(
                "select count(*) from journal_entries where description like 'Caisse de la journée du %' "
                        + "and description like '%Boutique attendu%compté 9 000 Ar%'",
                Integer.class);
        assertThat(traces).isPositive();
    }

    @Test
    void getCash_dayClosedBeforeTheCashWasRecorded_hasNoAmount() throws Exception {
        // Arrange
        jdbcTemplate.update("update business_days set status = 'CLOSED' where business_date = ?", TODAY);

        // Act
        var line = cashOf("STORE");

        // Assert
        assertThat(line.get("expected")).isNull();
        assertThat(line.get("otherMethods")).isNull();
        assertThat(line.get("counted")).isNull();
        assertThat(line.get("gap")).isNull();
    }

    @Test
    void getChecklist_administrator_returnsTheServerCounts() throws Exception {
        mockMvc.perform(get(CHECKLIST).header(HttpHeaders.AUTHORIZATION, token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.deliveriesDone").isNumber())
                .andExpect(jsonPath("$.deliveriesTotal").isNumber())
                .andExpect(jsonPath("$.lateShootings").isNumber());
    }

    /** A sale written directly, without stock movement, on the given day. */
    private UUID sell(String code, PaymentMethod method, LocalDate day, String total, SalePayment... others)
            throws Exception {
        var articleId = createArticle(uniqueName());
        var dayId =
                jdbcTemplate.queryForObject("select id from business_days where business_date = ?", UUID.class, TODAY);
        var channelId = jdbcTemplate.queryForObject("select id from sales_channels where code = 'STORE'", UUID.class);
        var header = new SaleHeader(dayId, day, channelId, location(code), null, method, List.of(others));
        var line = new PricedSaleLine(articleId, BigDecimal.ONE, new BigDecimal(total), null);
        var number = "T-" + UUID.randomUUID().toString().substring(0, 13);
        return transactionTemplate
                .execute(tx -> saleRepository.save(Sale.record(number, header, List.of(line))))
                .getId();
    }

    private void countEveryStockLine() throws Exception {
        var counts = new ArrayList<String>();
        List<Map<String, Object>> locations = JsonPath.read(read(CLOSING), "$.locations");
        for (var location : locations) {
            for (var line : JsonPath.<List<Map<String, Object>>>read(location, "$.lines")) {
                var theoretical = amount(line, "theoretical");
                var reason = theoretical.signum() < 0 ? ",\"reason\":\"OTHER\"" : "";
                counts.add("{\"locationId\":\"%s\",\"articleId\":\"%s\",\"counted\":%s%s}"
                        .formatted(
                                location.get("locationId"),
                                line.get("articleId"),
                                theoretical.max(BigDecimal.ZERO).toPlainString(),
                                reason));
            }
        }
        if (!counts.isEmpty()) {
            send(COUNTS, body(counts.toArray(String[]::new))).andExpect(status().isOk());
        }
    }

    private ResultActions lock() throws Exception {
        return mockMvc.perform(post(LOCK).header(HttpHeaders.AUTHORIZATION, token));
    }

    private ResultActions save(String content) throws Exception {
        return send(CASH, content);
    }

    private ResultActions send(String url, String content) throws Exception {
        return mockMvc.perform(put(url).header(HttpHeaders.AUTHORIZATION, token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(content));
    }

    private String read(String url) throws Exception {
        return mockMvc.perform(get(url).header(HttpHeaders.AUTHORIZATION, token))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
    }

    private Map<String, Object> cashOf(String code) throws Exception {
        List<Map<String, Object>> lines = JsonPath.read(read(CASH), "$.locations[?(@.code=='%s')]".formatted(code));
        assertThat(lines).hasSize(1);
        return lines.getFirst();
    }

    private String count(String code, String amount) {
        return "{\"locationId\":\"%s\",\"counted\":%s}".formatted(location(code), amount);
    }

    private String count(String code, String amount, String floatLeft) {
        return "{\"locationId\":\"%s\",\"counted\":%s,\"floatLeft\":%s}".formatted(location(code), amount, floatLeft);
    }

    private static String body(String... counts) {
        return "{\"counts\":[%s]}".formatted(String.join(",", counts));
    }

    private static BigDecimal amount(Map<String, Object> line, String field) {
        return new BigDecimal(String.valueOf(line.get(field)));
    }

    private static BigDecimal added(Map<String, Object> before, Map<String, Object> after, String field) {
        return amount(after, field).subtract(amount(before, field));
    }
}
