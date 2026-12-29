package org.vvs.valimbavaka.feature.sale.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.endsWith;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.ResultActions;

import com.jayway.jsonpath.JsonPath;

import org.vvs.valimbavaka.feature.sale.domain.PaymentMethod;
import org.vvs.valimbavaka.feature.stock.controller.StockApiTestSupport;
import org.vvs.valimbavaka.feature.stock.domain.StockMovementType;
import org.vvs.valimbavaka.feature.user.domain.RoleName;
import org.vvs.valimbavaka.feature.user.domain.SellerTerms;
import org.vvs.valimbavaka.feature.user.domain.User;
import org.vvs.valimbavaka.feature.user.domain.UserProfile;
import org.vvs.valimbavaka.feature.user.repository.RoleRepository;
import org.vvs.valimbavaka.feature.user.repository.UserRepository;

/** VTE-01: a sale is recorded on a channel for a seller, in today's opened day, and takes the stock out. */
class SaleIT extends StockApiTestSupport {

    private static final String SALES = "/api/v1/sales";
    private static final String SELLER_PASSWORD = "mot-de-passe-vendeuse-long";

    @Autowired
    private RoleRepository roleRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private User seller;
    private String sellerToken;

    /** A sale needs today's day opened (JR-01); another test class may have removed it. */
    @BeforeEach
    void openTodayAndCreateSeller() throws Exception {
        var status = openDay().andReturn().getResponse().getStatus();
        assertThat(status).isIn(201, 409);
        endAutomaticPromotions();
        seller = createSeller();
        sellerToken = login(seller.getEmail());
    }

    @Test
    void createSale_storeChannel_returns201AndTakesTheStockOutOfTheStore() throws Exception {
        // Arrange
        var soap = createArticle(uniqueName());
        move(soap, "STORE", StockMovementType.RECEIPT, "10");

        // Act
        createSale(sellerToken, storeSale("CASH", line(soap, "3")))
                .andExpect(status().isCreated())
                .andExpect(header().string(HttpHeaders.LOCATION, startsWith("/api/v1/sales/")))
                .andExpect(jsonPath("$.number").value(startsWith("VTE-")))
                .andExpect(jsonPath("$.status").value("VALIDATED"))
                .andExpect(jsonPath("$.sellerId").value(seller.getId().toString()))
                .andExpect(jsonPath("$.stockLocationId").value(location("STORE").toString()))
                .andExpect(jsonPath("$.paymentMethod").value("CASH"))
                .andExpect(jsonPath("$.lines[0].unitPrice").value(8500.0))
                .andExpect(jsonPath("$.lines[0].lineTotal").value(25500.0))
                .andExpect(jsonPath("$.subtotal").value(25500.0))
                .andExpect(jsonPath("$.discountAmount").value(0.0))
                .andExpect(jsonPath("$.total").value(25500.0))
                .andExpect(jsonPath("$.businessDate").isNotEmpty());

        // Assert
        assertThat(balance(soap, "STORE")).isEqualByComparingTo("7");
    }

    @Test
    void createSale_offeredByTheAdministrator_takesAllTheStockButOnlyChargesTheRest() throws Exception {
        // Arrange : 3 savons à 8 500 Ar, dont 1 offert
        var soap = createArticle(uniqueName());
        move(soap, "STORE", StockMovementType.RECEIPT, "10");

        // Act
        var id = createdId(createSale(adminToken(), storeSale("CASH", offeredLine(soap, "3", "1")))
                .andExpect(jsonPath("$.subtotal").value(25500.0))
                .andExpect(jsonPath("$.discountAmount").value(8500.0))
                .andExpect(jsonPath("$.total").value(17000.0))
                .andExpect(jsonPath("$.promotionId").doesNotExist())
                .andExpect(jsonPath("$.lines[0].offeredQuantity").value(1.0)));

        // Assert
        assertThat(balance(soap, "STORE")).isEqualByComparingTo("7");
        mockMvc.perform(get("/api/v1/invoices/sales/" + id).header(HttpHeaders.AUTHORIZATION, bearer(adminToken())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lines[0].label").value(endsWith(" (dont 1 offert)")))
                .andExpect(jsonPath("$.total").value(17000.0));
    }

    @Test
    void createSale_wholeTicketOffered_isRecordedAtZero() throws Exception {
        // Arrange
        var soap = createArticle(uniqueName());
        move(soap, "STORE", StockMovementType.RECEIPT, "2");

        // Act + Assert
        createSale(adminToken(), storeSale("CASH", offeredLine(soap, "2", "2")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.total").value(0.0));
        assertThat(balance(soap, "STORE")).isEqualByComparingTo("0");
    }

    @Test
    void createSale_offeredBySeller_returns403AndTakesNoStock() throws Exception {
        // Arrange
        var soap = createArticle(uniqueName());
        move(soap, "STORE", StockMovementType.RECEIPT, "10");

        // Act
        createSale(sellerToken, storeSale("CASH", offeredLine(soap, "3", "1")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));

        // Assert
        assertThat(balance(soap, "STORE")).isEqualByComparingTo("10");
    }

    @Test
    void createSale_offeredAboveTheLineNegativeOrNotWhole_returns422() throws Exception {
        // Arrange
        var soap = createArticle(uniqueName());
        move(soap, "STORE", StockMovementType.RECEIPT, "10");

        // Act + Assert
        for (var offered : List.of("4", "-1", "0.5")) {
            createSale(adminToken(), storeSale("CASH", offeredLine(soap, "3", offered)))
                    .andExpect(status().isUnprocessableContent())
                    .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
        }
        assertThat(balance(soap, "STORE")).isEqualByComparingTo("10");
    }

    @Test
    void createSale_specialDiscountByTheAdministrator_lowersTheNetAndKeepsItApart() throws Exception {
        // Arrange : 3 savons à 8 500 Ar, 5 500 Ar accordés à la main (VTE-14)
        var soap = createArticle(uniqueName());
        move(soap, "STORE", StockMovementType.RECEIPT, "10");

        // Act
        var id = createdId(createSale(adminToken(), specialSale(soap, "5500"))
                .andExpect(jsonPath("$.subtotal").value(25500.0))
                .andExpect(jsonPath("$.discountAmount").value(5500.0))
                .andExpect(jsonPath("$.specialDiscountAmount").value(5500.0))
                .andExpect(jsonPath("$.total").value(20000.0))
                .andExpect(jsonPath("$.payments[0].amount").value(20000.0)));

        // Assert
        mockMvc.perform(get("/api/v1/invoices/sales/" + id).header(HttpHeaders.AUTHORIZATION, bearer(adminToken())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(20000.0));
    }

    @Test
    void createSale_specialDiscountBySeller_returns403AndTakesNoStock() throws Exception {
        // Arrange
        var soap = createArticle(uniqueName());
        move(soap, "STORE", StockMovementType.RECEIPT, "10");

        // Act
        createSale(sellerToken, specialSale(soap, "5500"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));

        // Assert
        assertThat(balance(soap, "STORE")).isEqualByComparingTo("10");
    }

    @Test
    void createSale_specialDiscountZeroNegativeOrWholeTicket_returns422() throws Exception {
        // Arrange
        var soap = createArticle(uniqueName());
        move(soap, "STORE", StockMovementType.RECEIPT, "10");

        // Act + Assert
        for (var amount : List.of("0", "-1", "25500", "30000", "1.234")) {
            createSale(adminToken(), specialSale(soap, amount))
                    .andExpect(status().isUnprocessableContent())
                    .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
        }
        assertThat(balance(soap, "STORE")).isEqualByComparingTo("10");
    }

    /** 3 units with a special discount. */
    private String specialSale(UUID articleId, String amount) {
        var sale = storeSale("CASH", line(articleId, "3"));
        return sale.substring(0, sale.lastIndexOf('}')) + ",\"specialDiscount\":" + amount + "}";
    }

    private static String offeredLine(UUID articleId, String quantity, String offered) {
        return "{\"articleId\":\"%s\",\"quantity\":%s,\"offeredQuantity\":%s}".formatted(articleId, quantity, offered);
    }

    @Test
    void createSale_paidWithTwoMethods_storesTheAmountOfEachAndPrintsThemOnTheInvoice() throws Exception {
        // Arrange : 3 × 8 500 = 25 500 Ar, dont 10 000 en MVola
        var soap = createArticle(uniqueName());
        move(soap, "STORE", StockMovementType.RECEIPT, "10");
        var body = shared("{\"paymentMethod\":\"MVOLA\",\"amount\":10000}", line(soap, "3"));

        // Act
        var id = createdId(createSale(sellerToken, body)
                .andExpect(jsonPath("$.paymentMethod").value("CASH"))
                .andExpect(jsonPath("$.payments.length()").value(2))
                .andExpect(jsonPath("$.payments[0].paymentMethod").value("CASH"))
                .andExpect(jsonPath("$.payments[0].amount").value(15500.0))
                .andExpect(jsonPath("$.payments[1].paymentMethod").value("MVOLA"))
                .andExpect(jsonPath("$.payments[1].amount").value(10000.0)));

        // Assert
        mockMvc.perform(get("/api/v1/invoices/sales/" + id).header(HttpHeaders.AUTHORIZATION, bearer(sellerToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.payments[0].amount").value(15500.0))
                .andExpect(jsonPath("$.payments[1].paymentMethod").value("MVOLA"))
                .andExpect(jsonPath("$.payments[1].amount").value(10000.0));
    }

    @Test
    void createSale_otherPaymentsInvalid_returns422AndTakesNoStock() throws Exception {
        // Arrange
        var soap = createArticle(uniqueName());
        move(soap, "STORE", StockMovementType.RECEIPT, "10");
        var part = "{\"paymentMethod\":\"%s\",\"amount\":%s}";

        // Act : tout le net, un montant nul, le mode principal répété, la livraison, un mode absent
        for (var other : List.of(
                part.formatted("MVOLA", "25500"),
                part.formatted("MVOLA", "0"),
                part.formatted("CASH", "10"),
                part.formatted("ON_DELIVERY", "10"),
                "{\"amount\":10}")) {
            assertValidationFailed(shared(other, line(soap, "3")));
        }

        // Assert
        assertThat(balance(soap, "STORE")).isEqualByComparingTo("10");
    }

    private String shared(String otherPayments, String lines) {
        return storeSale("CASH", lines).replace("\"lines\"", "\"otherPayments\":[" + otherPayments + "],\"lines\"");
    }

    @Test
    void createSale_facebookChannel_takesTheStockOutOfTheStore() throws Exception {
        // Arrange
        var soap = createArticle(uniqueName());
        move(soap, "STORE", StockMovementType.RECEIPT, "5");

        // Act
        createSale(sellerToken, body(channel("FACEBOOK"), seller.getId(), "MVOLA", line(soap, "2")))
                .andExpect(status().isCreated())
                .andExpect(
                        jsonPath("$.salesChannelId").value(channel("FACEBOOK").toString()))
                .andExpect(jsonPath("$.stockLocationId").value(location("STORE").toString()));

        // Assert
        assertThat(balance(soap, "STORE")).isEqualByComparingTo("3");
    }

    @Test
    void createSale_deliveryChannel_takesTheStockOutOfTheDeliveryLocation() throws Exception {
        // Arrange
        var soap = createArticle(uniqueName());
        move(soap, "DELIVERY", StockMovementType.RECEIPT, "4");

        // Act
        createSale(adminToken(), body(channel("DELIVERY"), seller.getId(), "ON_DELIVERY", line(soap, "1")))
                .andExpect(status().isCreated())
                .andExpect(
                        jsonPath("$.stockLocationId").value(location("DELIVERY").toString()));

        // Assert
        assertThat(balance(soap, "DELIVERY")).isEqualByComparingTo("3");
    }

    @Test
    void createSale_validSale_isTracedInTheJournalWithOneSaleMovementPerLine() throws Exception {
        // Arrange
        var soap = createArticle(uniqueName());
        move(soap, "STORE", StockMovementType.RECEIPT, "10");

        // Act
        var saleId = createdId(createSale(sellerToken, storeSale("CARD", line(soap, "2"))));

        // Assert
        var description = jdbcTemplate.queryForObject(
                "select description from journal_entries where resource_type = 'SALE' and resource_id = ? "
                        + "and action = 'CREATE'",
                String.class,
                saleId);
        assertThat(description).startsWith("Vente VTE-").endsWith(" · Boutique · 1 article(s) · 17 000 Ar · Carte");
        var movements = jdbcTemplate.queryForObject(
                "select count(*) from stock_movements where reference_id = ? and type = 'SALE' and quantity = -2",
                Integer.class,
                saleId);
        assertThat(movements).isEqualTo(1);
    }

    @Test
    void getSaleById_afterAPriceChange_keepsTheFrozenPrice() throws Exception {
        // Arrange
        var soap = createArticle(uniqueName());
        move(soap, "STORE", StockMovementType.RECEIPT, "10");
        var saleId = createdId(createSale(sellerToken, storeSale("CASH", line(soap, "1"))));
        jdbcTemplate.update("update articles set price = 9900 where id = ?", soap);

        // Act + Assert
        getSale(sellerToken, saleId)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lines[0].articleId").value(soap.toString()))
                .andExpect(jsonPath("$.lines[0].unitPrice").value(8500.0))
                .andExpect(jsonPath("$.lines[0].unitCost").doesNotExist())
                .andExpect(jsonPath("$.total").value(8500.0));
    }

    @ParameterizedTest
    @EnumSource(PaymentMethod.class)
    void createSale_eachPaymentMethod_isStoredWithTheSaleAndReturnedByGetById(PaymentMethod method) throws Exception {
        // Arrange
        var soap = createArticle(uniqueName());
        move(soap, "STORE", StockMovementType.RECEIPT, "5");

        // Act
        var saleId = createdId(createSale(sellerToken, storeSale(method.name(), line(soap, "1"))));

        // Assert
        var stored = jdbcTemplate.queryForObject("select payment_method from sales where id = ?", String.class, saleId);
        assertThat(stored).isEqualTo(method.name());
        getSale(sellerToken, saleId)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paymentMethod").value(method.name()));
    }

    @Test
    void createSale_unknownPaymentMethod_returns400AndRecordsNothing() throws Exception {
        // Arrange
        var soap = createArticle(uniqueName());
        move(soap, "STORE", StockMovementType.RECEIPT, "5");
        var before = countSales();

        // Act + Assert
        createSale(sellerToken, storeSale("CHEQUE", line(soap, "1")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("MALFORMED_REQUEST"));
        assertThat(countSales()).isEqualTo(before);
    }

    @Test
    void createSale_nullPaymentMethod_returns422() throws Exception {
        var soap = createArticle(uniqueName());
        assertValidationFailed("{\"salesChannelId\":\"%s\",\"sellerId\":\"%s\",\"paymentMethod\":null,\"lines\":[%s]}"
                .formatted(channel("STORE"), seller.getId(), line(soap, "1")));
    }

    @Test
    void createSale_notEnoughStock_returns409AndRecordsNothing() throws Exception {
        // Arrange
        var soap = createArticle(uniqueName());
        move(soap, "STORE", StockMovementType.RECEIPT, "1");
        var before = countSales();

        // Act
        createSale(sellerToken, storeSale("CASH", line(soap, "2")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CONFLICT"));

        // Assert
        assertThat(countSales()).isEqualTo(before);
        assertThat(balance(soap, "STORE")).isEqualByComparingTo("1");
    }

    @Test
    void createSale_dayNotOpened_returns409() throws Exception {
        // Arrange
        var soap = createArticle(uniqueName());
        move(soap, "STORE", StockMovementType.RECEIPT, "5");
        // LIV-03: a delivered order references its sale
        jdbcTemplate.update(
                "update delivery_orders set status = 'CANCELLED', sale_id = null where sale_id is not null");
        jdbcTemplate.update("delete from sale_payments");
        jdbcTemplate.update("delete from sale_lines");
        jdbcTemplate.update("delete from sales");
        jdbcTemplate.update("delete from business_day_transfers");
        jdbcTemplate.update("delete from business_days");

        // Act + Assert
        createSale(sellerToken, storeSale("CASH", line(soap, "1")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value(startsWith("La journée du ")));
        assertThat(balance(soap, "STORE")).isEqualByComparingTo("5");
    }

    @Test
    void createSale_inactiveArticle_returns422() throws Exception {
        // Arrange
        var soap = createArticle(uniqueName());
        move(soap, "STORE", StockMovementType.RECEIPT, "5");
        jdbcTemplate.update("update articles set is_active = false where id = ?", soap);

        // Act + Assert
        assertValidationFailed(storeSale("CASH", line(soap, "1")));
    }

    @Test
    void createSale_sameArticleTwice_returns422() throws Exception {
        var soap = createArticle(uniqueName());
        assertValidationFailed(storeSale("CASH", line(soap, "1") + "," + line(soap, "2")));
    }

    @Test
    void createSale_creditedToAnAdministrator_returns422() throws Exception {
        var soap = createArticle(uniqueName());
        var adminId = jdbcTemplate.queryForObject("select id from users where email = ?", UUID.class, ADMIN_EMAIL);
        assertValidationFailed(body(channel("STORE"), adminId, "CASH", line(soap, "1")));
    }

    @Test
    void createSale_unknownChannel_returns422() throws Exception {
        var soap = createArticle(uniqueName());
        assertValidationFailed(body(UUID.randomUUID(), seller.getId(), "CASH", line(soap, "1")));
    }

    @Test
    void createSale_noLineOrZeroQuantityOrMissingPayment_returns422() throws Exception {
        var soap = createArticle(uniqueName());
        assertValidationFailed(storeSale("CASH", ""));
        assertValidationFailed(storeSale("CASH", line(soap, "0")));
        assertValidationFailed("{\"salesChannelId\":\"%s\",\"sellerId\":\"%s\",\"lines\":[%s]}"
                .formatted(channel("STORE"), seller.getId(), line(soap, "1")));
    }

    @Test
    void createSale_halfAPiece_returns422AndRecordsNothing() throws Exception {
        // Arrange
        var articleId = createArticle(uniqueName());
        move(articleId, "STORE", StockMovementType.RECEIPT, "5");
        var before = countSales();

        // Act + Assert
        assertValidationFailed(storeSale("CASH", line(articleId, "0.5")));
        assertThat(countSales()).isEqualTo(before);
    }

    @Test
    void createSale_missingSeller_returns422() throws Exception {
        var soap = createArticle(uniqueName());
        assertValidationFailed("{\"salesChannelId\":\"%s\",\"paymentMethod\":\"CASH\",\"lines\":[%s]}"
                .formatted(channel("STORE"), line(soap, "1")));
    }

    @Test
    void createSale_unknownArticle_returns404() throws Exception {
        createSale(sellerToken, storeSale("CASH", line(UUID.randomUUID(), "1")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
    }

    @Test
    void createSale_serverFieldsInTheBody_areIgnored() throws Exception {
        // Arrange
        var soap = createArticle(uniqueName());
        move(soap, "STORE", StockMovementType.RECEIPT, "5");
        var forcedId = UUID.randomUUID();
        var body = """
                {"id":"%s","number":"VTE-9999","status":"CANCELLED","total":1,"salesChannelId":"%s",
                 "sellerId":"%s","paymentMethod":"CASH",
                 "lines":[{"articleId":"%s","quantity":1,"unitPrice":1}]}
                """.formatted(forcedId, channel("STORE"), seller.getId(), soap);

        // Act + Assert
        createSale(sellerToken, body)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(not(forcedId.toString())))
                .andExpect(jsonPath("$.number").value(not("VTE-9999")))
                .andExpect(jsonPath("$.status").value("VALIDATED"))
                .andExpect(jsonPath("$.lines[0].unitPrice").value(8500.0))
                .andExpect(jsonPath("$.total").value(8500.0));
    }

    @Test
    void createSale_sentAgainOnceTheKeyIsPurged_returnsTheFirstSaleAndSellsNothing() throws Exception {
        // Arrange : la réponse mémorisée a disparu (renvoi très tardif), la vente a gardé la clé
        var soap = createArticle(uniqueName());
        move(soap, "STORE", StockMovementType.RECEIPT, "10");
        var key = UUID.randomUUID();
        var body = storeSale("CASH", line(soap, "2"));
        var first = createdId(createSaleOnce(body, key));
        jdbcTemplate.update("delete from idempotency_keys where idempotency_key = ?", key);

        // Act
        var second = createdId(createSaleOnce(body, key));

        // Assert
        assertThat(second).isEqualTo(first);
        assertThat(balance(soap, "STORE")).isEqualByComparingTo("8");
    }

    @Test
    void createSale_amountTooLargeForTheColumns_returns422AndRecordsNothing() throws Exception {
        // Arrange
        var soap = createArticle(uniqueName());
        jdbcTemplate.update("update articles set price = 99999999999.99 where id = ?", soap);
        var before = countSales();

        // Act + Assert
        assertValidationFailed(storeSale("CASH", line(soap, "999999999")));
        assertThat(countSales()).isEqualTo(before);
    }

    @Test
    void createSale_withoutToken_returns401() throws Exception {
        mockMvc.perform(post(SALES).contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
    }

    @Test
    void createSaleAndForm_deliveryDriver_return403() throws Exception {
        var driverToken = tokenOf(RoleName.DELIVERY_DRIVER);
        var soap = createArticle(uniqueName());
        createSale(driverToken, storeSale("CASH", line(soap, "1")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
        mockMvc.perform(get(SALES + "/form").header(HttpHeaders.AUTHORIZATION, bearer(driverToken)))
                .andExpect(status().isForbidden());
    }

    @Test
    void getSaleById_unknownSale_returns404() throws Exception {
        getSale(sellerToken, UUID.randomUUID())
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
    }

    @Test
    void getForm_seller_returnsChannelsWithTheirLocationSellersAndSellableArticlesWithStock() throws Exception {
        // Arrange
        var soap = createArticle(uniqueName());
        move(soap, "STORE", StockMovementType.RECEIPT, "6");
        var store = location("STORE").toString();
        var article = "$.articles[?(@.id == '%s')]".formatted(soap);
        var channelPath = "$.channels[?(@.code == '%s')].stockLocationId";
        var sellerName = "$.sellers[?(@.id == '%s')].firstName".formatted(seller.getId());

        // Act + Assert
        mockMvc.perform(get(SALES + "/form").header(HttpHeaders.AUTHORIZATION, bearer(sellerToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nextNumber").isNumber())
                .andExpect(jsonPath(channelPath.formatted("STORE")).value(store))
                .andExpect(jsonPath(channelPath.formatted("PHONE")).value(store))
                .andExpect(jsonPath(sellerName).value("Aina"))
                .andExpect(jsonPath("$.sellers[0].email").doesNotExist())
                .andExpect(jsonPath(article + ".price").value(8500.0))
                .andExpect(jsonPath(article + ".unit").value("PIECE"))
                .andExpect(jsonPath(article + ".stock['" + store + "']").value(6.0));
    }

    private ResultActions openDay() throws Exception {
        return mockMvc.perform(post("/api/v1/days")
                .header(HttpHeaders.AUTHORIZATION, bearer(adminToken()))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"lines\":[]}"));
    }

    private ResultActions createSale(String token, String body) throws Exception {
        return mockMvc.perform(post(SALES)
                .header(HttpHeaders.AUTHORIZATION, bearer(token))
                .contentType(MediaType.APPLICATION_JSON)
                .content(body));
    }

    private ResultActions createSaleOnce(String body, UUID key) throws Exception {
        return mockMvc.perform(post(SALES)
                .header(HttpHeaders.AUTHORIZATION, bearer(sellerToken))
                .header("Idempotency-Key", key)
                .contentType(MediaType.APPLICATION_JSON)
                .content(body));
    }

    private ResultActions getSale(String token, UUID saleId) throws Exception {
        return mockMvc.perform(get(SALES + "/" + saleId).header(HttpHeaders.AUTHORIZATION, bearer(token)));
    }

    private void assertValidationFailed(String body) throws Exception {
        createSale(sellerToken, body)
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
    }

    private static UUID createdId(ResultActions actions) throws Exception {
        var json = actions.andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();
        return UUID.fromString(JsonPath.read(json, "$.id"));
    }

    private static String body(UUID channelId, UUID sellerId, String payment, String lines) {
        return "{\"salesChannelId\":\"%s\",\"sellerId\":\"%s\",\"paymentMethod\":\"%s\",\"lines\":[%s]}"
                .formatted(channelId, sellerId, payment, lines);
    }

    private String storeSale(String payment, String lines) {
        return body(channel("STORE"), seller.getId(), payment, lines);
    }

    private static String line(UUID articleId, String quantity) {
        return "{\"articleId\":\"%s\",\"quantity\":%s}".formatted(articleId, quantity);
    }

    private UUID channel(String code) {
        return jdbcTemplate.queryForObject("select id from sales_channels where code = ?", UUID.class, code);
    }

    private Integer countSales() {
        return jdbcTemplate.queryForObject("select count(*) from sales", Integer.class);
    }

    private BigDecimal balance(UUID articleId, String locationCode) {
        return jdbcTemplate.queryForObject(
                "select coalesce(sum(quantity), 0) from stock_movements where article_id = ? and location_id = ?",
                BigDecimal.class,
                articleId,
                location(locationCode));
    }

    /** Prénom en tête de l'ordre alphabétique : le formulaire ne liste que les 100 premières vendeuses. */
    private User createSeller() {
        var email = "vendeuse-" + UUID.randomUUID() + "@valimbavaka.mg";
        var role = roleRepository.findByName(RoleName.SELLER).orElseThrow();
        var profile = new UserProfile(email, "Aina", "Rakoto");
        var terms = new SellerTerms(channel("STORE"), new BigDecimal("5.00"));
        return userRepository.save(User.create(profile, passwordEncoder.encode(SELLER_PASSWORD), role, terms));
    }

    private String login(String email) throws Exception {
        var body = "{\"email\":\"%s\",\"password\":\"%s\"}".formatted(email, SELLER_PASSWORD);
        var json = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
        return JsonPath.read(json, "$.accessToken");
    }
}
