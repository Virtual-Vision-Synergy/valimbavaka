package org.vvs.valimbavaka.feature.dashboard.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.ResultActions;

import com.jayway.jsonpath.JsonPath;

import org.vvs.valimbavaka.feature.stock.controller.StockApiTestSupport;
import org.vvs.valimbavaka.feature.stock.domain.StockMovementType;
import org.vvs.valimbavaka.feature.user.domain.RoleName;
import org.vvs.valimbavaka.feature.user.domain.SellerTerms;
import org.vvs.valimbavaka.feature.user.domain.User;
import org.vvs.valimbavaka.feature.user.domain.UserProfile;
import org.vvs.valimbavaka.feature.user.repository.RoleRepository;
import org.vvs.valimbavaka.feature.user.repository.UserRepository;

/**
 * DSH-05: dashboard of a chosen period, administrator only. Each test moves its sales to a month of the 1970s that no
 * other test uses, so the figures are exact and not differences.
 */
class DashboardPeriodIT extends StockApiTestSupport {

    private static final String PERIOD = "/api/v1/dashboard/period";
    private static final AtomicInteger MONTHS = new AtomicInteger();

    @Autowired
    private RoleRepository roleRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private User seller;
    private UUID soap;
    private LocalDate day;

    /** A sale needs today's day opened (JR-01); another test class may have removed it. */
    @BeforeEach
    void openTodayCreateSellerAndStock() throws Exception {
        endAutomaticPromotions();
        var status = mockMvc.perform(post("/api/v1/days")
                        .header(HttpHeaders.AUTHORIZATION, bearer(adminToken()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"lines\":[]}"))
                .andReturn()
                .getResponse()
                .getStatus();
        assertThat(status).isIn(201, 409);
        var role = roleRepository.findByName(RoleName.SELLER).orElseThrow();
        var terms = new SellerTerms(channel("STORE"), new BigDecimal("5.00"));
        var profile = new UserProfile("vendeuse-" + UUID.randomUUID() + "@valimbavaka.mg", "Miora", "Rakoto");
        seller = userRepository.save(User.create(profile, passwordEncoder.encode("mot-de-passe-long-1"), role, terms));
        soap = createArticle(uniqueName());
        move(soap, "STORE", StockMovementType.RECEIPT, "50");
        day = LocalDate.of(1971, 1, 15).plusMonths(MONTHS.getAndIncrement());
    }

    @AfterEach
    void removeExpensesAndDeactivateSeller() {
        jdbcTemplate.update("delete from expenses where business_date < date '1980-01-01'");
        jdbcTemplate.update("update users set is_active = false where id = ?", seller.getId());
    }

    @Test
    void getPeriod_withoutToken_returns401() throws Exception {
        mockMvc.perform(get(PERIOD))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
    }

    @Test
    void getPeriod_sellerAndDeliveryDriver_return403() throws Exception {
        read("", tokenOf(RoleName.SELLER))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
        read("", tokenOf(RoleName.DELIVERY_DRIVER))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
    }

    @Test
    void getPeriod_threeDays_comparesTheFiguresWithTheThreeDaysBefore() throws Exception {
        // Arrange: 3 soaps in the period, 1 the day before it, 1 out of both periods
        saleOn(day, "2");
        saleOn(day.plusDays(2), "1");
        saleOn(day.minusDays(1), "1");
        saleOn(day.minusDays(4), "1");
        expenseOn(day.plusDays(1), "5500");
        expenseOn(day.minusDays(2), "1000");

        // Act
        var result = period(day, day.plusDays(2));

        // Assert
        result.andExpect(status().isOk())
                .andExpect(jsonPath("$.previousFrom").value(day.minusDays(3).toString()))
                .andExpect(jsonPath("$.previousTo").value(day.minusDays(1).toString()))
                .andExpect(jsonPath("$.kpis.revenue.value").value(25500.0))
                .andExpect(jsonPath("$.kpis.revenue.previousValue").value(8500.0))
                .andExpect(jsonPath("$.kpis.revenue.changePercent").value(200.0))
                .andExpect(jsonPath("$.kpis.expenses.value").value(5500.0))
                .andExpect(jsonPath("$.kpis.expenses.previousValue").value(1000.0))
                .andExpect(jsonPath("$.kpis.net.value").value(20000.0))
                .andExpect(jsonPath("$.kpis.net.changePercent").value(166.7))
                .andExpect(jsonPath("$.kpis.salesCount.value").value(2))
                .andExpect(jsonPath("$.kpis.averageBasket.value").value(12750.0));
    }

    @Test
    void getPeriod_threeDays_givesTheCurveTheSplitAndTheRankingsOfThePeriod() throws Exception {
        // Arrange
        saleOn(day, "2");
        saleOn(day.plusDays(2), "1");
        saleOn(day.plusDays(3), "1");
        var store = "$.byChannel[?(@.salesChannelId=='%s')]".formatted(channel("STORE"));
        var miora = "$.sellers[?(@.sellerId=='%s')]".formatted(seller.getId());

        // Act
        var result = period(day, day.plusDays(2));

        // Assert
        result.andExpect(status().isOk())
                .andExpect(jsonPath("$.points.length()").value(3))
                .andExpect(jsonPath("$.points[0].date").value(day.toString()))
                .andExpect(jsonPath("$.points[0].revenue").value(17000.0))
                .andExpect(jsonPath("$.points[1].revenue").value(0.0))
                .andExpect(jsonPath("$.points[2].revenue").value(8500.0))
                .andExpect(jsonPath("$.byRange[0].revenue").value(25500.0))
                .andExpect(jsonPath("$.byRange[0].sharePercent").value(100.0))
                .andExpect(jsonPath(store + ".revenue").value(25500.0))
                .andExpect(jsonPath("$.topArticles.length()").value(1))
                .andExpect(jsonPath("$.topArticles[0].articleId").value(soap.toString()))
                .andExpect(jsonPath("$.topArticles[0].quantity").value(3.0))
                .andExpect(jsonPath(miora + ".revenue").value(25500.0))
                .andExpect(jsonPath(miora + ".salesCount").value(2));
    }

    @Test
    void getPeriod_saleReturnedLater_isTakenOffOnTheDayOfTheReturn() throws Exception {
        // Arrange
        var sale = saleOn(day, "1");
        jdbcTemplate.update(
                "update sales set status = 'REVERSED', reversed_on = ? where id = ?", day.plusDays(1), sale);

        // Act + Assert
        period(day, day.plusDays(1))
                .andExpect(jsonPath("$.kpis.revenue.value").value(0.0))
                .andExpect(jsonPath("$.points[0].revenue").value(8500.0))
                .andExpect(jsonPath("$.points[1].revenue").value(-8500.0));
        period(day.plusDays(1), day.plusDays(1))
                .andExpect(jsonPath("$.kpis.revenue.value").value(-8500.0))
                .andExpect(jsonPath("$.kpis.revenue.changePercent").value(-200.0));
    }

    @Test
    void getPeriod_emptyPeriod_returnsZerosAndNoPercentage() throws Exception {
        period(day, day)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.kpis.revenue.value").value(0.0))
                .andExpect(jsonPath("$.kpis.revenue.changePercent").isEmpty())
                .andExpect(jsonPath("$.points.length()").value(1))
                .andExpect(jsonPath("$.byRange[0].sharePercent").value(0.0))
                .andExpect(jsonPath("$.topArticles").isEmpty());
    }

    @Test
    void getPeriod_withoutDates_returnsTheLastSevenDays() throws Exception {
        var today = LocalDate.now(ZoneId.of("Indian/Antananarivo"));
        read("", adminToken())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.from").value(today.minusDays(6).toString()))
                .andExpect(jsonPath("$.to").value(today.toString()))
                .andExpect(jsonPath("$.points.length()").value(7));
    }

    @Test
    void getPeriod_longestPeriod_returns366Points() throws Exception {
        period(day.minusDays(365), day)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.points.length()").value(366));
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "?from=2026-11-10",
                "?to=2026-11-10",
                "?from=2026-11-10&to=",
                "?from=2026-11-11&to=2026-11-10",
                "?from=2025-11-10&to=2026-11-11"
            })
    void getPeriod_unusablePeriod_returns422(String query) throws Exception {
        read(query, adminToken())
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
    }

    @Test
    void getPeriod_unreadableDate_returns400() throws Exception {
        read("?from=10/11/2026&to=2026-11-11", adminToken())
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("MALFORMED_REQUEST"));
    }

    private ResultActions period(LocalDate from, LocalDate to) throws Exception {
        return read("?from=%s&to=%s".formatted(from, to), adminToken());
    }

    private ResultActions read(String query, String token) throws Exception {
        return mockMvc.perform(get(PERIOD + query).header(HttpHeaders.AUTHORIZATION, bearer(token)));
    }

    /** A sale of soaps at 8500 recorded today through the API, then moved to {@code date}. */
    private UUID saleOn(LocalDate date, String quantity) throws Exception {
        var line = "{\"articleId\":\"%s\",\"quantity\":%s}".formatted(soap, quantity);
        var body = "{\"salesChannelId\":\"%s\",\"sellerId\":\"%s\",\"paymentMethod\":\"CASH\",\"lines\":[%s]}"
                .formatted(channel("STORE"), seller.getId(), line);
        var json = mockMvc.perform(post("/api/v1/sales")
                        .header(HttpHeaders.AUTHORIZATION, bearer(adminToken()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();
        var sale = UUID.fromString(JsonPath.read(json, "$.id"));
        jdbcTemplate.update("update sales set business_date = ? where id = ?", date, sale);
        return sale;
    }

    private void expenseOn(LocalDate date, String amount) {
        jdbcTemplate.update(
                "insert into expenses (id, number, business_date, stock_location_id, amount, category,"
                        + " payment_method, reason, recorded_by_name, status, created_at, updated_at)"
                        + " values (?, ?, ?, ?, ?, 'MEAL', 'CASH', 'Repas', 'Miora Rakoto', 'VALIDATED', now(), now())",
                UUID.randomUUID(),
                UUID.randomUUID().toString().substring(0, 20),
                date,
                location("STORE"),
                new BigDecimal(amount));
    }

    private UUID channel(String code) {
        return jdbcTemplate.queryForObject("select id from sales_channels where code = ?", UUID.class, code);
    }
}
