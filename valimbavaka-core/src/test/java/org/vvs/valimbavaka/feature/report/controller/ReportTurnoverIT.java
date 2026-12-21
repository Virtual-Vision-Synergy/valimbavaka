package org.vvs.valimbavaka.feature.report.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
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
 * Turnover rules shared by every report (RPT-01 to RPT-05, VTE-08): discounts spread over the lines, credit notes
 * counted on their own day, articles without a range. Each test moves its sales to a month of the 1980s that no other
 * test uses, so the figures are exact and not differences.
 */
class ReportTurnoverIT extends StockApiTestSupport {

    private static final AtomicInteger MONTHS = new AtomicInteger();

    @Autowired
    private RoleRepository roleRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private User seller;
    private LocalDate day;
    private UUID soap;
    private UUID cream;
    private UUID soapRange;
    private UUID creamRange;

    /** Opens today's day (JR-01), creates a seller and two articles at 8500 of two ranges. */
    @BeforeEach
    void openTodayCreateSellerAndArticles() throws Exception {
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
        var email = "vendeuse-" + UUID.randomUUID() + "@valimbavaka.mg";
        seller = userRepository.save(User.create(
                new UserProfile(email, "Miora", "Rakoto"), passwordEncoder.encode("mot-de-passe-long-1"), role, terms));
        day = LocalDate.of(1980, 1, 10).plusMonths(MONTHS.getAndIncrement());
        var ranges = jdbcTemplate.queryForList("select id from product_ranges order by code limit 2", UUID.class);
        soapRange = ranges.get(0);
        creamRange = ranges.get(1);
        soap = article(soapRange);
        cream = article(creamRange);
    }

    @AfterEach
    void deactivateSeller() {
        jdbcTemplate.update("update users set is_active = false where id = ?", seller.getId());
    }

    @Test
    void getReport_globalDiscount_rangesArticlesAndChannelsAddUpToTheNetTurnover() throws Exception {
        // Arrange: 8500 + 17000, 10 % off the whole sale spread by amount
        var sale = saleOn(day, List.of(soap, cream), List.of("1", "2"));
        discount(sale, "2550", "850", "1700");

        // Act + Assert
        month().andExpect(jsonPath("$.sales.revenue").value(22950.0))
                .andExpect(jsonPath("$.sales.averageBasket").value(22950.0))
                .andExpect(jsonPath("$.ranges.revenue").value(22950.0))
                .andExpect(jsonPath("$.ranges.items[0].revenue").value(15300.0))
                .andExpect(jsonPath("$.ranges.items[1].revenue").value(7650.0))
                .andExpect(jsonPath("$.ranking.revenue").value(22950.0))
                .andExpect(jsonPath("$.ranking.items[0].margin").value(9059.0));
        channels(day).andExpect(jsonPath("$.totalRevenue").value(22950.0));
    }

    @Test
    void getReport_discountOnOneRange_lowersOnlyThatRange() throws Exception {
        // Arrange: 3400 off the cream only
        var sale = saleOn(day, List.of(soap, cream), List.of("1", "2"));
        discount(sale, "3400", "0", "3400");

        // Act + Assert
        report("MONTH", day, "&rangeId=" + creamRange)
                .andExpect(jsonPath("$.sales.revenue").value(13600.0))
                .andExpect(jsonPath("$.trend[9].revenue").value(13600.0));
        report("MONTH", day, "&rangeId=" + soapRange)
                .andExpect(jsonPath("$.sales.revenue").value(8500.0));
        month().andExpect(jsonPath("$.sales.revenue").value(22100.0))
                .andExpect(jsonPath("$.ranges.revenue").value(22100.0));
    }

    @Test
    void getReport_creditNoteTheSameDay_countsTheSaleNowhere() throws Exception {
        // Arrange
        saleOn(day, List.of(soap), List.of("1"));
        var cancelled = saleOn(day, List.of(cream), List.of("2"));
        jdbcTemplate.update("update sales set status = 'CANCELLED' where id = ?", cancelled);

        // Act + Assert
        month().andExpect(jsonPath("$.sales.revenue").value(8500.0))
                .andExpect(jsonPath("$.sales.salesCount").value(1))
                .andExpect(jsonPath("$.ranges.items.length()").value(1))
                .andExpect(jsonPath("$.ranking.items.length()").value(1));
    }

    @Test
    void getReport_creditNoteTheNextDay_leavesTheClosedDayAndMakesTheDayOfTheReturnNegative() throws Exception {
        // Arrange
        var sale = saleOn(day, List.of(soap, cream), List.of("1", "2"));
        var before = report("DAY", day, "").andReturn().getResponse().getContentAsString();

        // Act
        reverse(sale, day.plusDays(1));

        // Assert: the day of the sale is the same to the letter, the day after carries the credit note
        assertThat(report("DAY", day, "").andReturn().getResponse().getContentAsString())
                .isEqualTo(before);
        report("DAY", day.plusDays(1), "")
                .andExpect(jsonPath("$.sales.revenue").value(-25500.0))
                .andExpect(jsonPath("$.sales.salesCount").value(0))
                .andExpect(jsonPath("$.sales.averageBasket").value(0.0))
                .andExpect(jsonPath("$.trend[0].revenue").value(-25500.0))
                .andExpect(jsonPath("$.ranges.revenue").value(-25500.0))
                .andExpect(jsonPath("$.ranges.items[0].share").value(0.0))
                .andExpect(jsonPath("$.ranking.items.length()").value(0));
        month().andExpect(jsonPath("$.sales.revenue").value(0.0))
                .andExpect(jsonPath("$.sales.salesCount").value(1))
                .andExpect(jsonPath("$.trend[9].revenue").value(25500.0))
                .andExpect(jsonPath("$.trend[10].revenue").value(-25500.0));
    }

    @Test
    void getChannelDashboard_creditNoteTheNextDay_isTakenOffTheChannelOnItsOwnDay() throws Exception {
        // Arrange
        reverse(saleOn(day, List.of(soap), List.of("2")), day.plusDays(1));
        var store = "$.channels[?(@.salesChannelId=='" + channel("STORE") + "')]";

        // Act + Assert
        channels(day)
                .andExpect(jsonPath("$.totalRevenue").value(17000.0))
                .andExpect(jsonPath("$.totalSalesCount").value(1));
        channels(day.plusDays(1))
                .andExpect(jsonPath("$.totalRevenue").value(-17000.0))
                .andExpect(jsonPath("$.totalSalesCount").value(0))
                .andExpect(jsonPath(store + ".revenue").value(-17000.0))
                .andExpect(jsonPath(store + ".revenueSharePercent").value(0.0));
    }

    @Test
    void getReport_partOfTheArticlesReturnedLater_ranksTheNetQuantityAndMargin() throws Exception {
        // Arrange: 3 soaps then 1 soap, the second sale is credited within the month
        saleOn(day, List.of(soap), List.of("3"));
        reverse(saleOn(day, List.of(soap), List.of("1")), day.plusDays(5));

        // Act + Assert: 3 x (8500 - 3120.50)
        month().andExpect(jsonPath("$.ranking.items[0].quantity").value(3.0))
                .andExpect(jsonPath("$.ranking.items[0].revenue").value(25500.0))
                .andExpect(jsonPath("$.ranking.items[0].margin").value(16138.5))
                .andExpect(jsonPath("$.ranking.items[0].share").value(100.0));
    }

    @Test
    void getReport_articleWithoutRange_isListedApartSoTheRangesAddUp() throws Exception {
        // Arrange
        var loose = article(null);
        saleOn(day, List.of(soap, loose), List.of("1", "3"));

        // Act + Assert
        month().andExpect(jsonPath("$.sales.revenue").value(34000.0))
                .andExpect(jsonPath("$.ranges.revenue").value(34000.0))
                .andExpect(jsonPath("$.ranges.items.length()").value(2))
                .andExpect(jsonPath("$.ranges.items[0].label").value("Sans gamme"))
                .andExpect(jsonPath("$.ranges.items[0].rangeId").isEmpty())
                .andExpect(jsonPath("$.ranges.items[0].share").value(75.0));
    }

    private ResultActions month() throws Exception {
        return report("MONTH", day, "");
    }

    private ResultActions report(String granularity, LocalDate date, String filters) throws Exception {
        return read("/api/v1/reports?granularity=" + granularity + "&date=" + date + filters);
    }

    private ResultActions channels(LocalDate date) throws Exception {
        return read("/api/v1/sales/channel-dashboard?from=" + date + "&to=" + date);
    }

    private ResultActions read(String url) throws Exception {
        return mockMvc.perform(get(url).header(HttpHeaders.AUTHORIZATION, bearer(adminToken())))
                .andExpect(status().isOk());
    }

    /** A sale recorded today through the API, then moved to {@code date}. */
    private UUID saleOn(LocalDate date, List<UUID> articles, List<String> quantities) throws Exception {
        var sale = createSale("STORE", articles, quantities);
        jdbcTemplate.update("update sales set business_date = ? where id = ?", date, sale);
        return sale;
    }

    private void reverse(UUID sale, LocalDate date) {
        jdbcTemplate.update("update sales set status = 'REVERSED', reversed_on = ? where id = ?", date, sale);
    }

    /** Discount of a two-line sale and its part on each line, as {@code Sale.record} spreads it (see SaleTest). */
    private void discount(UUID sale, String amount, String first, String second) {
        var total = new BigDecimal(amount);
        jdbcTemplate.update(
                "update sales set discount_amount = ?, total = subtotal - ? where id = ?", total, total, sale);
        var sql = "update sale_lines set net_total = line_total - ? where sale_id = ? and line_number = ?";
        jdbcTemplate.update(sql, new BigDecimal(first), sale, 0);
        jdbcTemplate.update(sql, new BigDecimal(second), sale, 1);
    }

    /** A finished article (price 8500, cost 3120.50) of the range, with stock in the store. */
    private UUID article(UUID rangeId) throws Exception {
        var article = createArticle(uniqueName());
        jdbcTemplate.update("update articles set range_id = ? where id = ?", rangeId, article);
        move(article, "STORE", StockMovementType.RECEIPT, "50");
        return article;
    }

    private UUID createSale(String channelCode, List<UUID> articles, List<String> quantities) throws Exception {
        var lines = new StringBuilder();
        for (int index = 0; index < articles.size(); index++) {
            var line = "{\"articleId\":\"%s\",\"quantity\":%s}".formatted(articles.get(index), quantities.get(index));
            lines.append(index == 0 ? "" : ",").append(line);
        }
        var body = "{\"salesChannelId\":\"%s\",\"sellerId\":\"%s\",\"paymentMethod\":\"CASH\",\"lines\":[%s]}"
                .formatted(channel(channelCode), seller.getId(), lines);
        var json = mockMvc.perform(post("/api/v1/sales")
                        .header(HttpHeaders.AUTHORIZATION, bearer(adminToken()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();
        return UUID.fromString(JsonPath.read(json, "$.id"));
    }

    private UUID channel(String code) {
        return jdbcTemplate.queryForObject("select id from sales_channels where code = ?", UUID.class, code);
    }
}
