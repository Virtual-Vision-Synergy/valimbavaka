package org.vvs.valimbavaka.feature.invoice.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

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
 * FAC-04: credit note of a sale whose day is closed (J1), issued on the opened day (J2 = today). A sale can only be
 * recorded today: each test records it, then moves it with its invoice, its commission and its stock movements to a
 * closed day of the past, read by no other test class.
 */
class CreditNoteAfterClosingIT extends StockApiTestSupport {

    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Indian/Antananarivo");
    private static final LocalDate CLOSED_DAY = LocalDate.of(2003, 3, 3);
    private static final String INVOICES = "/api/v1/invoices";
    private static final String REASON = "Produit défectueux rapporté le lendemain";

    @Autowired
    private RoleRepository roleRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private PlatformTransactionManager transactionManager;

    private UUID soap;
    private UUID sale;
    private UUID invoice;

    /** J1: 10 pieces in the store, 3 sold, day closed; J2: today, opened. */
    @BeforeEach
    void sellOnADayThatIsNowClosed() throws Exception {
        endAutomaticPromotions();
        assertThat(openDay().andReturn().getResponse().getStatus()).isIn(201, 409);
        soap = createArticle(uniqueName());
        move(soap, "STORE", StockMovementType.RECEIPT, "10");
        sale = recordSale(createSeller());
        invoice = jdbcTemplate.queryForObject("select id from invoices where sale_id = ?", UUID.class, sale);
        moveToTheClosedDay();
    }

    @Test
    void issueCreditNote_saleOfAClosedDay_reversesTheSaleOnTheOpenDayAndPutsTheArticlesBack() throws Exception {
        // Act
        issue(REASON)
                // Assert
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.businessDate").value(today().toString()))
                .andExpect(jsonPath("$.number").value(startsWith("AV-%d-".formatted(today().getYear()))))
                .andExpect(jsonPath("$.total").value(25500.0));
        var reversed = saleRow();
        assertThat(reversed.get("status")).isEqualTo("REVERSED");
        assertThat(reversed.get("reversed_on")).hasToString(today().toString());
        assertThat(reversed.get("business_date")).hasToString(CLOSED_DAY.toString());
        assertThat(storeStock()).isEqualByComparingTo("10");
        assertThat(returnsOfToday()).isEqualTo(1);
    }

    @Test
    void issueCreditNote_saleOfAClosedDay_leavesTheInvoiceOnItsDayAndTracesTheReversal() throws Exception {
        // Act
        issue(REASON).andExpect(status().isCreated());

        // Assert
        var invoiceRow =
                jdbcTemplate.queryForMap("select status, business_date, total from invoices where id = ?", invoice);
        assertThat(invoiceRow.get("status")).isEqualTo("REVERSED");
        assertThat(invoiceRow.get("business_date")).hasToString(CLOSED_DAY.toString());
        assertThat((BigDecimal) invoiceRow.get("total")).isEqualByComparingTo("25500");
        var journal = jdbcTemplate.queryForList(
                "select description from journal_entries where resource_type = 'SALE' and resource_id = ? "
                        + "and action = 'REVERSE'",
                String.class,
                sale);
        assertThat(journal).hasSize(1);
        assertThat(journal.getFirst())
                .startsWith("Contre-passation de la vente VTE-")
                .endsWith(REASON);
    }

    @Test
    void issueCreditNote_saleOfAClosedDay_keepsTheSalesBookOfThatDayAndIsNegativeToday() throws Exception {
        // Arrange
        var number = jdbcTemplate.queryForObject("select number from invoices where id = ?", String.class, invoice);
        assertThat(totalsOfTheBook(CLOSED_DAY, number)).containsExactly(25500.0);

        // Act
        issue(REASON).andExpect(status().isCreated());

        // Assert
        assertThat(totalsOfTheBook(CLOSED_DAY, number)).containsExactly(25500.0);
        assertThat(totalsOfTheBook(today(), number)).containsExactly(-25500.0);
    }

    @Test
    void issueCreditNote_saleOfAClosedDay_isAReturnOfTodayInTheClosingReconciliation() throws Exception {
        // Act
        issue(REASON).andExpect(status().isCreated());

        // Assert: opening 7 + returned 3 = theoretical 10 = stock of the system, nothing sold today
        var line = closingLineOfTheStore();
        assertThat(number(line, "opening")).isEqualTo(7.0);
        assertThat(number(line, "sold")).isZero();
        assertThat(number(line, "returned")).isEqualTo(3.0);
        assertThat(number(line, "theoretical")).isEqualTo(10.0);
        assertThat(number(line, "systemStock")).isEqualTo(10.0);
        assertThat(number(line, "gap")).isZero();
    }

    @Test
    void issueCreditNote_saleOfAClosedDay_cancelsItsCommission() throws Exception {
        // Act
        issue(REASON).andExpect(status().isCreated());

        // Assert
        var commissions = jdbcTemplate.queryForList(
                "select status from commissions where source_type = 'SALE' and source_id = ?", String.class, sale);
        assertThat(commissions).containsExactly("CANCELLED");
    }

    @Test
    void issueCreditNote_secondOneForTheSameSale_returns409WithoutASecondReturn() throws Exception {
        // Arrange
        issue(REASON).andExpect(status().isCreated());

        // Act + Assert
        issue("Deuxième tentative")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CONFLICT"));
        assertThat(creditNotes()).isEqualTo(1);
        assertThat(storeStock()).isEqualByComparingTo("10");
    }

    @Test
    void issueCreditNote_twoRequestsAtTheSameTime_issuesOneCreditNoteAndReturnsTheStockOnce() throws Exception {
        // Arrange
        var token = adminToken();
        var executor = Executors.newFixedThreadPool(2);
        List<Callable<Integer>> tasks = List.of(
                () -> issue(token, "Demande 1").andReturn().getResponse().getStatus(),
                () -> issue(token, "Demande 2").andReturn().getResponse().getStatus());

        // Act
        var statuses = new ArrayList<Integer>();
        try {
            for (var future : executor.invokeAll(tasks)) {
                statuses.add(future.get());
            }
        } finally {
            executor.shutdown();
        }

        // Assert
        assertThat(statuses).containsExactlyInAnyOrder(201, 409);
        assertThat(creditNotes()).isEqualTo(1);
        assertThat(returnsOfToday()).isEqualTo(1);
        assertThat(storeStock()).isEqualByComparingTo("10");
    }

    @Test
    void issueCreditNote_noDayOpenedToday_returns409SayingToOpenTheDay() throws Exception {
        // Arrange: every day moves back in time, so that none is today's
        jdbcTemplate.update("update business_days set business_date = business_date - 400");

        // Act + Assert
        try {
            issue(REASON)
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.code").value("CONFLICT"))
                    .andExpect(jsonPath("$.detail").value(containsString("Ouvrez la journée pour émettre un avoir.")));
        } finally {
            jdbcTemplate.update("update business_days set business_date = business_date + 400");
        }
        assertNothingChanged();
    }

    @Test
    void issueCreditNote_todayAlreadyClosed_returns409AndChangesNothing() throws Exception {
        // Arrange
        jdbcTemplate.update("update business_days set status = 'CLOSED' where business_date = ?", today());

        // Act + Assert
        try {
            issue(REASON)
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.detail").value(containsString("prochaine journée")));
        } finally {
            jdbcTemplate.update("update business_days set status = 'OPEN' where business_date = ?", today());
        }
        assertNothingChanged();
    }

    private void assertNothingChanged() {
        assertThat(saleRow().get("status")).isEqualTo("VALIDATED");
        assertThat(saleRow().get("reversed_on")).isNull();
        assertThat(creditNotes()).isZero();
        assertThat(storeStock()).isEqualByComparingTo("7");
    }

    /** The movements are append-only (trigger): it is disabled for the time of this transaction only. */
    private void moveToTheClosedDay() {
        jdbcTemplate.update(
                "insert into business_days (id, business_date, status, created_at, updated_at) "
                        + "values (gen_random_uuid(), ?, 'CLOSED', now(), now()) "
                        + "on conflict (business_date) do nothing",
                CLOSED_DAY);
        var dayId = jdbcTemplate.queryForObject(
                "select id from business_days where business_date = ?", UUID.class, CLOSED_DAY);
        jdbcTemplate.update(
                "update sales set business_day_id = ?, business_date = ? where id = ?", dayId, CLOSED_DAY, sale);
        jdbcTemplate.update("update invoices set business_date = ? where id = ?", CLOSED_DAY, invoice);
        jdbcTemplate.update("update commissions set business_date = ? where source_id = ?", CLOSED_DAY, sale);
        var noon = Timestamp.from(CLOSED_DAY.atTime(12, 0).atZone(BUSINESS_ZONE).toInstant());
        new TransactionTemplate(transactionManager).executeWithoutResult(status -> {
            jdbcTemplate.execute("set local session_replication_role = replica");
            jdbcTemplate.update("update stock_movements set occurred_at = ? where article_id = ?", noon, soap);
        });
    }

    private static LocalDate today() {
        return LocalDate.now(BUSINESS_ZONE);
    }

    private ResultActions issue(String reason) throws Exception {
        return issue(adminToken(), reason);
    }

    private ResultActions issue(String token, String reason) throws Exception {
        return mockMvc.perform(post(INVOICES + "/" + invoice + "/credit-note")
                .header(HttpHeaders.AUTHORIZATION, bearer(token))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"reason\":\"%s\"}".formatted(reason)));
    }

    private Map<String, Object> saleRow() {
        return jdbcTemplate.queryForMap("select status, business_date, reversed_on from sales where id = ?", sale);
    }

    private BigDecimal storeStock() {
        return jdbcTemplate.queryForObject(
                "select coalesce(sum(quantity), 0) from stock_movements where article_id = ? and location_id = ?",
                BigDecimal.class,
                soap,
                location("STORE"));
    }

    private int returnsOfToday() {
        return jdbcTemplate.queryForObject(
                "select count(*) from stock_movements where reference_id = ? and type = 'RETURN' and quantity = 3 "
                        + "and (occurred_at at time zone 'Indian/Antananarivo')::date = ?",
                Integer.class,
                sale,
                today());
    }

    private int creditNotes() {
        return jdbcTemplate.queryForObject(
                "select count(*) from credit_notes where invoice_id = ?", Integer.class, invoice);
    }

    /** Totals of the lines of one day of the sales book that carry the number of the invoice (invoice, credit note). */
    private List<Double> totalsOfTheBook(LocalDate day, String invoiceNumber) throws Exception {
        var json = mockMvc.perform(get(INVOICES + "/sales-book")
                        .param("from", day.toString())
                        .param("to", day.toString())
                        .param("search", invoiceNumber)
                        .header(HttpHeaders.AUTHORIZATION, bearer(adminToken())))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
        List<Number> totals = JsonPath.read(json, "$.items[*].total");
        return totals.stream().map(Number::doubleValue).toList();
    }

    private Map<String, Object> closingLineOfTheStore() throws Exception {
        var json = mockMvc.perform(get("/api/v1/days/closing").header(HttpHeaders.AUTHORIZATION, bearer(adminToken())))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
        List<Map<String, Object>> lines =
                JsonPath.read(json, "$.locations[?(@.code=='STORE')].lines[?(@.articleId=='%s')]".formatted(soap));
        assertThat(lines).hasSize(1);
        return lines.getFirst();
    }

    private static double number(Map<String, Object> line, String field) {
        return ((Number) line.get(field)).doubleValue();
    }

    private UUID recordSale(User seller) throws Exception {
        var body = "{\"salesChannelId\":\"%s\",\"sellerId\":\"%s\",\"paymentMethod\":\"CASH\",\"lines\":[%s]}"
                .formatted(channel("STORE"), seller.getId(), "{\"articleId\":\"%s\",\"quantity\":3}".formatted(soap));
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

    private ResultActions openDay() throws Exception {
        return mockMvc.perform(post("/api/v1/days")
                .header(HttpHeaders.AUTHORIZATION, bearer(adminToken()))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"lines\":[]}"));
    }

    private UUID channel(String code) {
        return jdbcTemplate.queryForObject("select id from sales_channels where code = ?", UUID.class, code);
    }

    private User createSeller() {
        var email = "vendeuse-" + UUID.randomUUID() + "@valimbavaka.mg";
        var role = roleRepository.findByName(RoleName.SELLER).orElseThrow();
        var profile = new UserProfile(email, "Miora", "Rakoto");
        var terms = new SellerTerms(channel("STORE"), new BigDecimal("5.00"));
        return userRepository.save(User.create(profile, passwordEncoder.encode(PASSWORD), role, terms));
    }
}
