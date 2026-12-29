package org.vvs.valimbavaka.feature.stock.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.UUID;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import com.jayway.jsonpath.JsonPath;

import org.vvs.valimbavaka.feature.stock.domain.StockMovementType;
import org.vvs.valimbavaka.feature.user.domain.RoleName;

/** Stock report (xlsx and PDF, stocks.read) and PDF of the restock orders (stocks.restock). */
class StockExportIT extends StockApiTestSupport {

    private static final String EXPORT = STOCKS + "/exportable/export";
    private static final String RESTOCK_ORDERS = STOCKS + "/restock-orders";
    private static final String DRAFT_PDF = RESTOCK_ORDERS + "/draft/pdf";

    @Test
    void exportStocks_xlsx_hasOneRowPerArticleWithItsQuantitiesAndValue() throws Exception {
        // Arrange
        var name = uniqueName();
        var articleId = createArticle(name, "3000");
        move(articleId, "WAREHOUSE", StockMovementType.RECEIPT, "10");
        move(articleId, "STORE", StockMovementType.RECEIPT, "2");

        // Act
        var bytes = mockMvc.perform(authorized(get(EXPORT).param("search", name), adminToken()))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION, containsString("etat-du-stock.xlsx")))
                .andReturn()
                .getResponse()
                .getContentAsByteArray();

        // Assert
        try (var workbook = new XSSFWorkbook(new ByteArrayInputStream(bytes))) {
            var sheet = workbook.getSheet("Stock");
            assertThat(sheet.getLastRowNum()).isEqualTo(1);
            var row = sheet.getRow(1);
            assertThat(row.getCell(1).getStringCellValue()).isEqualTo(name);
            assertThat(row.getCell(3).getNumericCellValue()).isEqualTo(10);
            assertThat(row.getCell(4).getNumericCellValue()).isEqualTo(2);
            assertThat(row.getCell(7).getNumericCellValue()).isEqualTo(12);
            assertThat(row.getCell(9).getNumericCellValue()).isEqualTo(36_000);
        }
    }

    @Test
    void exportStocks_deactivatedArticle_staysInTheReportOnlyWhileItHasStock() throws Exception {
        // Arrange: same prefix, one still in stock, the other never moved
        var prefix = uniqueName();
        var stocked = createArticle(prefix + "-A", "1000");
        move(stocked, "STORE", StockMovementType.RECEIPT, "3");
        jdbcTemplate.update(
                "update articles set is_active = false where id in (?, ?)", stocked, createArticle(prefix + "-B"));

        // Act + Assert
        mockMvc.perform(authorized(get(STOCKS + "/exportable").param("search", prefix), adminToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalCount").value(1))
                .andExpect(jsonPath("$.items[0].name").value(prefix + "-A (Désactivé)"))
                .andExpect(jsonPath("$.items[0].value").value(3000.0));
    }

    @Test
    void exportStocks_xlsxBySeller_hasTheQuantitiesButNoValue() throws Exception {
        // Arrange
        var name = uniqueName();
        move(createArticle(name, "3000"), "WAREHOUSE", StockMovementType.RECEIPT, "10");
        var request = get(EXPORT).param("search", name);

        // Act
        var bytes = mockMvc.perform(authorized(request, tokenOf(RoleName.SELLER)))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsByteArray();

        // Assert
        try (var workbook = new XSSFWorkbook(new ByteArrayInputStream(bytes))) {
            var row = workbook.getSheet("Stock").getRow(1);
            assertThat(row.getCell(7).getNumericCellValue()).isEqualTo(10);
            assertThat(new DataFormatter().formatCellValue(row.getCell(9))).isEmpty();
        }
    }

    @Test
    void exportStocks_pdfBySeller_isAllowedLikeTheList() throws Exception {
        // Arrange
        var name = uniqueName();
        createArticle(name);
        var request = get(EXPORT + "/pdf").param("search", name);

        // Act
        var bytes = mockMvc.perform(authorized(request, tokenOf(RoleName.SELLER)))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_PDF))
                .andReturn()
                .getResponse()
                .getContentAsByteArray();

        // Assert
        assertThat(textOf(bytes)).contains("État du stock").contains("Seuil minimum");
    }

    @ParameterizedTest
    @ValueSource(strings = {EXPORT, EXPORT + "/pdf"})
    void exportStocks_withoutTokenOrWithDeliveryDriverRole_isRefused(String url) throws Exception {
        mockMvc.perform(get(url)).andExpect(status().isUnauthorized());
        mockMvc.perform(authorized(get(url), tokenOf(RoleName.DELIVERY_DRIVER))).andExpect(status().isForbidden());
    }

    @Test
    void getDraftPdf_articleUnderThreshold_returnsADraftAndCreatesNoOrder() throws Exception {
        // Arrange
        var articleId = createArticle(uniqueName());
        var before = orderCount();

        // Act
        var bytes = mockMvc.perform(draft(articleId, adminToken()))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_PDF))
                .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION, containsString("brouillon")))
                .andReturn()
                .getResponse()
                .getContentAsByteArray();

        // Assert
        assertThat(textOf(bytes)).contains("BROUILLON").contains("1 article(s) à commander");
        assertThat(orderCount()).isEqualTo(before);
    }

    @Test
    void getDraftPdf_articleAtItsThreshold_returns409() throws Exception {
        // Arrange
        var articleId = createArticle(uniqueName());
        move(articleId, "WAREHOUSE", StockMovementType.RECEIPT, "40");

        // Act + Assert
        mockMvc.perform(draft(articleId, adminToken()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CONFLICT"));
    }

    @Test
    void getDraftPdf_withoutTokenOrWithSellerRole_isRefused() throws Exception {
        mockMvc.perform(json(DRAFT_PDF, UUID.randomUUID())).andExpect(status().isUnauthorized());
        mockMvc.perform(draft(UUID.randomUUID(), tokenOf(RoleName.SELLER))).andExpect(status().isForbidden());
    }

    @Test
    void getRestockOrderPdf_generatedOrder_isNamedAfterItsReference() throws Exception {
        // Arrange
        var token = adminToken();
        var created = mockMvc.perform(authorized(json(RESTOCK_ORDERS, createArticle(uniqueName())), token))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();
        String url = RESTOCK_ORDERS + "/" + JsonPath.read(created, "$.id") + "/pdf";
        String reference = JsonPath.read(created, "$.reference");

        // Act + Assert
        mockMvc.perform(authorized(get(url), token))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION, containsString(reference + ".pdf")));
        mockMvc.perform(authorized(get(url), tokenOf(RoleName.SELLER))).andExpect(status().isForbidden());
    }

    @Test
    void getRestockOrderPdf_unknownOrder_returns404() throws Exception {
        var url = RESTOCK_ORDERS + "/" + UUID.randomUUID() + "/pdf";

        mockMvc.perform(authorized(get(url), adminToken())).andExpect(status().isNotFound());
    }

    private static MockHttpServletRequestBuilder draft(UUID articleId, String token) {
        return authorized(json(DRAFT_PDF, articleId), token);
    }

    private static MockHttpServletRequestBuilder json(String url, UUID articleId) {
        return post(url)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"articleIds\":[\"%s\"]}".formatted(articleId));
    }

    private static MockHttpServletRequestBuilder authorized(MockHttpServletRequestBuilder request, String token) {
        return request.header(HttpHeaders.AUTHORIZATION, bearer(token));
    }

    private long orderCount() {
        var count = jdbcTemplate.queryForObject("select count(*) from restock_orders", Long.class);
        return count == null ? 0 : count;
    }

    private static String textOf(byte[] pdf) throws IOException {
        try (var document = Loader.loadPDF(pdf)) {
            return new PDFTextStripper().getText(document);
        }
    }
}
