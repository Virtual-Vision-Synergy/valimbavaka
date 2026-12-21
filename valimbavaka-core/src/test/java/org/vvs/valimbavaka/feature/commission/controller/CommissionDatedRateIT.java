package org.vvs.valimbavaka.feature.commission.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.UUID;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import com.jayway.jsonpath.JsonPath;

import org.vvs.valimbavaka.feature.stock.controller.StockApiTestSupport;
import org.vvs.valimbavaka.feature.stock.domain.StockMovementType;
import org.vvs.valimbavaka.feature.user.domain.RoleName;

/**
 * COM-05 (client decision of 21/12/2026): the recalculation gives each sale the rate in force on its business day. A
 * sale only exists today: the test moves its commission, or the start of a rate, back in time in the database. One
 * article sells for 8 500 Ar; the seller is paid 5 % on her own (425 Ar).
 */
class CommissionDatedRateIT extends StockApiTestSupport {

    private static final LocalDate TODAY = LocalDate.now(ZoneId.of("Indian/Antananarivo"));
    private static final LocalDate YESTERDAY = TODAY.minusDays(1);
    private static final LocalDate LONG_AGO = TODAY.minusDays(30);
    private static final String RULES = "/api/v1/commission-rules";
    private static final String USERS = "/api/v1/users";

    private UUID channelId;
    private String sellerEmail;
    private UUID sellerId;

    /** A sale needs today's day opened (JR-01); the seller is created through the API, so her rate is dated. */
    @BeforeEach
    void openTodayWithAChannelAndASellerPaidFivePercentForAMonth() throws Exception {
        var opened = mockMvc.perform(asAdmin(post("/api/v1/days"), "{\"lines\":[]}"))
                .andReturn()
                .getResponse()
                .getStatus();
        assertThat(opened).isIn(201, 409);
        endAutomaticPromotions();
        channelId = createChannel();
        sellerEmail = "vendeuse-" + UUID.randomUUID() + "@valimbavaka.mg";
        var creation = sellerBody("5.00", "\"password\":\"mot-de-passe-vendeuse-long\"");
        sellerId = idOf(asAdmin(post(USERS), creation));
        assertThat(moveRateStart(sellerId, LONG_AGO)).isEqualTo(1);
    }

    /** The test channels are deactivated: a sale only reads the first 100 active channels. */
    @AfterEach
    void deactivateTestChannels() {
        jdbcTemplate.update("update sales_channels set is_active = false where code like 'IT-%'");
    }

    @Test
    void recalculate_ruleRaisedToday_keepsTheFormerRateOnTheFormerSales() throws Exception {
        // Arrange : 8 % depuis un mois, une vente hier et une aujourd'hui, puis 12 % à partir d'aujourd'hui
        var ruleId = createRule("8", LONG_AGO);
        var before = createSale(YESTERDAY);
        var after = createSale(TODAY);
        updateRule(ruleId, "12", null);

        // Act
        recalculate(1, 1);

        // Assert : 8 500 × 8 % = 680 Ar, 8 500 × 12 % = 1 020 Ar ; relancé, plus rien ne change
        assertThat(amountOf(before)).isEqualByComparingTo("680");
        assertThat(amountOf(after)).isEqualByComparingTo("1020");
        recalculate(0, 2);
    }

    @Test
    void recalculate_backdatedRule_appliesItToTheFormerSales() throws Exception {
        // Arrange : ventes payées au taux de la vendeuse, puis une règle de 3 % antidatée à hier
        var older = createSale(YESTERDAY.minusDays(1));
        var yesterday = createSale(YESTERDAY);
        createRule("3", YESTERDAY);

        // Act
        recalculate(1, 1);

        // Assert
        assertThat(amountOf(older)).isEqualByComparingTo("425");
        assertThat(amountOf(yesterday)).isEqualByComparingTo("255");
    }

    @Test
    void recalculate_ruleDeactivatedToday_fallsBackToTheSellerRateFromTodayOnly() throws Exception {
        // Arrange
        var ruleId = createRule("8", LONG_AGO);
        var before = createSale(YESTERDAY);
        var after = createSale(TODAY);
        mockMvc.perform(asAdmin(patch(RULES + "/" + ruleId + "/status"), "{\"active\":false}"))
                .andExpect(status().isOk());

        // Act
        recalculate(1, 1);

        // Assert
        assertThat(amountOf(before)).isEqualByComparingTo("680");
        assertThat(amountOf(after)).isEqualByComparingTo("425");
    }

    @Test
    void recalculate_sellerRateChangedToday_keepsTheFormerRateOnTheFormerSales() throws Exception {
        // Arrange : la vendeuse passe de 5 % à 10 % aujourd'hui
        var before = createSale(YESTERDAY);
        var after = createSale(TODAY);
        mockMvc.perform(asAdmin(put(USERS + "/" + sellerId), sellerBody("10.00", "\"active\":true")))
                .andExpect(status().isOk());

        // Act
        recalculate(1, 1);

        // Assert
        assertThat(amountOf(before)).isEqualByComparingTo("425");
        assertThat(amountOf(after)).isEqualByComparingTo("850");
    }

    @Test
    void recalculate_validatedCommission_isNeverChangedByABackdatedRule() throws Exception {
        // Arrange
        var sale = createSale(YESTERDAY);
        mockMvc.perform(asAdmin(post("/api/v1/commissions/validation"), period()))
                .andExpect(status().isOk());
        createRule("3", LONG_AGO);

        // Act
        recalculate(0, 0);

        // Assert
        assertThat(amountOf(sale)).isEqualByComparingTo("425");
    }

    @Test
    void createRule_futureDate_returns422AndTodayIsTheDefault() throws Exception {
        // Act + Assert
        mockMvc.perform(asAdmin(post(RULES), ruleBody("3", TODAY.plusDays(1))))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
        mockMvc.perform(asAdmin(post(RULES), ruleBody("3", null)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.effectiveFrom").value(TODAY.toString()));
    }

    @Test
    void updateRule_twiceTheSameDay_keepsOnePeriodWithTheLastRate() throws Exception {
        // Arrange
        var ruleId = createRule("8", LONG_AGO);

        // Act
        updateRule(ruleId, "12", null);
        updateRule(ruleId, "15", null);

        // Assert
        var rates = jdbcTemplate.queryForList(
                "select rate from commission_rate_periods where target_id = ? order by effective_from",
                BigDecimal.class,
                channelId);
        assertThat(rates).containsExactly(new BigDecimal("8.00"), new BigDecimal("15.00"));
        mockMvc.perform(get(RULES + "/" + ruleId).header(HttpHeaders.AUTHORIZATION, bearer(adminToken())))
                .andExpect(jsonPath("$.effectiveFrom").value(TODAY.toString()));
    }

    /** Recalculates the month of the seller and checks how many commissions changed or not. */
    private void recalculate(int updated, int unchanged) throws Exception {
        mockMvc.perform(asAdmin(post("/api/v1/commissions/recalculation"), period()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.updatedCount").value(updated))
                .andExpect(jsonPath("$.unchangedCount").value(unchanged));
    }

    private String period() {
        return "{\"sellerId\":\"%s\",\"from\":\"%s\",\"to\":\"%s\"}".formatted(sellerId, LONG_AGO, TODAY);
    }

    private BigDecimal amountOf(String saleNumber) {
        var sql = "select amount from commissions where source_number = ?";
        return jdbcTemplate.queryForObject(sql, BigDecimal.class, saleNumber);
    }

    private int moveRateStart(UUID targetId, LocalDate from) {
        var sql = "update commission_rate_periods set effective_from = ? where target_id = ?";
        return jdbcTemplate.update(sql, from, targetId);
    }

    private UUID createRule(String rate, LocalDate effectiveFrom) throws Exception {
        return idOf(asAdmin(post(RULES), ruleBody(rate, effectiveFrom)));
    }

    private void updateRule(UUID ruleId, String rate, @Nullable LocalDate effectiveFrom) throws Exception {
        mockMvc.perform(asAdmin(put(RULES + "/" + ruleId), ruleBody(rate, effectiveFrom)))
                .andExpect(status().isOk());
    }

    private String ruleBody(String rate, @Nullable LocalDate effectiveFrom) {
        var date = effectiveFrom == null ? "null" : "\"" + effectiveFrom + "\"";
        return "{\"name\":\"Règle %s\",\"salesChannelId\":\"%s\",\"rate\":%s,\"base\":\"REVENUE\",\"effectiveFrom\":%s}"
                .formatted(UUID.randomUUID(), channelId, rate, date);
    }

    private String sellerBody(String rate, String extra) {
        var roleId =
                jdbcTemplate.queryForObject("select id from roles where name = ?", UUID.class, RoleName.SELLER.name());
        var identity = "\"email\":\"%s\",\"firstName\":\"Miora\",\"lastName\":\"Rakoto\"".formatted(sellerEmail);
        var terms = "\"roleId\":\"%s\",\"salesChannelId\":\"%s\",\"commissionRate\":%s";
        return "{" + identity + "," + terms.formatted(roleId, channelId, rate) + "," + extra + "}";
    }

    /** One-article sale of the seller; its commission is moved to the given business day. Returns its number. */
    private String createSale(LocalDate day) throws Exception {
        var articleId = createArticle(uniqueName());
        move(articleId, "STORE", StockMovementType.RECEIPT, "10");
        var line = "{\"articleId\":\"%s\",\"quantity\":1}".formatted(articleId);
        var body = "{\"salesChannelId\":\"%s\",\"sellerId\":\"%s\",\"paymentMethod\":\"CASH\",\"lines\":[%s]}"
                .formatted(channelId, sellerId, line);
        String number = JsonPath.read(created(asAdmin(post("/api/v1/sales"), body)), "$.number");
        jdbcTemplate.update("update commissions set business_date = ? where source_number = ?", day, number);
        return number;
    }

    private UUID createChannel() {
        var id = UUID.randomUUID();
        var code = "IT-" + id.toString().substring(0, 8);
        jdbcTemplate.update("insert into sales_channels (id, code, label) values (?, ?, ?)", id, code, code);
        return id;
    }

    private UUID idOf(MockHttpServletRequestBuilder request) throws Exception {
        return UUID.fromString(JsonPath.read(created(request), "$.id"));
    }

    private String created(MockHttpServletRequestBuilder request) throws Exception {
        return mockMvc.perform(request)
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();
    }

    private MockHttpServletRequestBuilder asAdmin(MockHttpServletRequestBuilder request, String body) throws Exception {
        return request.header(HttpHeaders.AUTHORIZATION, bearer(adminToken()))
                .contentType(MediaType.APPLICATION_JSON)
                .content(body);
    }
}
