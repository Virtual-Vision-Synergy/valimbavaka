package org.vvs.valimbavaka.feature.dashboard.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;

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
 * DSH-01: state of the day, turnover, best articles and sellers of the month, administrator only. The database is
 * shared with the other test classes: every test reads the overview before and after its own sale and compares.
 */
class DashboardOverviewIT extends StockApiTestSupport {

    private static final String OVERVIEW = "/api/v1/dashboard/overview";
    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Indian/Antananarivo");

    @Autowired
    private RoleRepository roleRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private User seller;
    private UUID soap;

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
        var email = "vendeuse-" + UUID.randomUUID() + "@valimbavaka.mg";
        var role = roleRepository.findByName(RoleName.SELLER).orElseThrow();
        var terms = new SellerTerms(channel("STORE"), new BigDecimal("5.00"));
        seller = userRepository.save(User.create(
                new UserProfile(email, "Miora", "Rakoto"), passwordEncoder.encode("mot-de-passe-long-1"), role, terms));
        soap = createArticle(uniqueName());
        move(soap, "STORE", StockMovementType.RECEIPT, "50");
    }

    /** The sale screen reads the first 100 sellers only: the one made here must not stay among them. */
    @AfterEach
    void deactivateSeller() {
        jdbcTemplate.update("update users set is_active = false where id = ?", seller.getId());
    }

    @Test
    void getOverview_withoutToken_returns401() throws Exception {
        mockMvc.perform(get(OVERVIEW))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
    }

    @Test
    void getOverview_sellerAndDeliveryDriver_return403() throws Exception {
        mockMvc.perform(get(OVERVIEW).header(HttpHeaders.AUTHORIZATION, bearer(tokenOf(RoleName.SELLER))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
        mockMvc.perform(get(OVERVIEW).header(HttpHeaders.AUTHORIZATION, bearer(tokenOf(RoleName.DELIVERY_DRIVER))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
    }

    @Test
    void getOverview_administrator_returnsTheOpeningOfTodayAndTheMonth() throws Exception {
        overview()
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.businessDate")
                        .value(LocalDate.now(BUSINESS_ZONE).toString()))
                .andExpect(jsonPath("$.day.status").value("OPEN"))
                .andExpect(jsonPath("$.day.openedAt").isNotEmpty())
                .andExpect(jsonPath("$.day.closedAt").isEmpty())
                .andExpect(jsonPath("$.month.revenue").isNumber())
                .andExpect(jsonPath("$.topArticles").isArray());
    }

    @Test
    void getOverview_newSale_raisesTheMonthAndTheSellerWithHerTarget() throws Exception {
        // Arrange
        jdbcTemplate.update("update users set monthly_target = 650000 where id = ?", seller.getId());
        var before = JsonPath.<Number>read(json(), "$.month.revenue").doubleValue();

        // Act
        createSale("2");
        var after = json();

        // Assert
        assertThat(JsonPath.<Number>read(after, "$.month.revenue").doubleValue() - before)
                .isEqualTo(17000.0);
        var row = "$.sellers[?(@.sellerId=='%s')]".formatted(seller.getId());
        assertThat(JsonPath.<List<Number>>read(after, row + ".revenue")
                        .getFirst()
                        .doubleValue())
                .isEqualTo(17000.0);
        assertThat(JsonPath.<List<Number>>read(after, row + ".salesCount")
                        .getFirst()
                        .intValue())
                .isEqualTo(1);
        assertThat(JsonPath.<List<Number>>read(after, row + ".target")
                        .getFirst()
                        .doubleValue())
                .isEqualTo(650000.0);
        assertThat(JsonPath.<List<Number>>read(after, row + ".achieved")
                        .getFirst()
                        .doubleValue())
                .isEqualTo(17000.0);
    }

    @Test
    void getOverview_salonServiceOfTheSeller_countsTowardsHerTargetLikeHerFollowUp() throws Exception {
        // Arrange : 17 000 de ventes, puis une prestation de 40 000 (commission écrite directement)
        jdbcTemplate.update("update users set monthly_target = 114000 where id = ?", seller.getId());
        createSale("2");
        jdbcTemplate.update(
                "insert into commissions (id, source_type, source_id, source_number, seller_id, seller_name, "
                        + "sales_channel_id, business_date, revenue, base_amount, calculation_base, rate, "
                        + "rate_source, amount, status, created_at, updated_at) "
                        + "values (gen_random_uuid(), 'SERVICE_RECORD', gen_random_uuid(), 'PRE-9001', ?, "
                        + "'Miora Rakoto', ?, ?, 40000, 40000, 'REVENUE', 5, 'SELLER', 2000, "
                        + "'CALCULATED', now(), now())",
                seller.getId(),
                channel("STORE"),
                LocalDate.now(BUSINESS_ZONE));

        // Act
        var row = "$.sellers[?(@.sellerId=='%s')]".formatted(seller.getId());
        var achieved = JsonPath.<List<Number>>read(json(), row + ".achieved");

        // Assert : même avancement que « Mes commissions », 57 000 / 114 000
        assertThat(achieved.getFirst().doubleValue()).isEqualTo(57000.0);
        mockMvc.perform(get("/api/v1/commissions/follow-up")
                        .param("sellerId", seller.getId().toString())
                        .header(HttpHeaders.AUTHORIZATION, bearer(adminToken())))
                .andExpect(jsonPath("$.revenue").value(57000.0))
                .andExpect(jsonPath("$.targetProgressPercent").value(50.0));
    }

    private ResultActions overview() throws Exception {
        return mockMvc.perform(get(OVERVIEW).header(HttpHeaders.AUTHORIZATION, bearer(adminToken())));
    }

    private String json() throws Exception {
        return overview().andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
    }

    private String createSale(String quantity) throws Exception {
        var line = "{\"articleId\":\"%s\",\"quantity\":%s}".formatted(soap, quantity);
        var body = "{\"salesChannelId\":\"%s\",\"sellerId\":\"%s\",\"paymentMethod\":\"CASH\",\"lines\":[%s]}"
                .formatted(channel("STORE"), seller.getId(), line);
        var response = mockMvc.perform(post("/api/v1/sales")
                        .content(body)
                        .header(HttpHeaders.AUTHORIZATION, bearer(adminToken()))
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();
        return JsonPath.read(response, "$.number");
    }

    private UUID channel(String code) {
        return jdbcTemplate.queryForObject("select id from sales_channels where code = ?", UUID.class, code);
    }
}
