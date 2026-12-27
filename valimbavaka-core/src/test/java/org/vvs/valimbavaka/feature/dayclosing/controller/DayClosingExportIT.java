package org.vvs.valimbavaka.feature.dayclosing.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.io.ByteArrayInputStream;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.StreamSupport;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

import com.jayway.jsonpath.JsonPath;

import org.vvs.valimbavaka.feature.stock.controller.StockApiTestSupport;
import org.vvs.valimbavaka.feature.stock.domain.StockMovementType;
import org.vvs.valimbavaka.feature.user.domain.RoleName;
import org.vvs.valimbavaka.shared.excel.web.ExcelHttpMessageConverter;

/** JR-06: the closing of a locked day as xlsx and PDF, with the figures frozen by the lock. */
class DayClosingExportIT extends StockApiTestSupport {

    private static final String CLOSING = "/api/v1/days/closing";
    private static final String XLSX = CLOSING + "/export";
    private static final String PDF = CLOSING + "/export/pdf";
    private static final LocalDate TODAY = LocalDate.now(ZoneId.of("Indian/Antananarivo"));
    private static final DataFormatter FORMATTER = new DataFormatter();

    private UUID soap;
    private String soapName;

    @BeforeEach
    void openTodayAndStockTheStore() throws Exception {
        closeTheOlderDays();
        var opened = mockMvc.perform(post("/api/v1/days")
                        .header(HttpHeaders.AUTHORIZATION, bearer(adminToken()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"lines\":[]}"))
                .andReturn()
                .getResponse()
                .getStatus();
        assertThat(opened).isIn(201, 409);
        soapName = uniqueName();
        soap = createArticle(soapName);
        move(soap, "STORE", StockMovementType.TRANSFER, "10");
    }

    @AfterEach
    void reopenTodayAndRemoveTheCounts() {
        jdbcTemplate.update("update business_days set status = 'OPEN' where business_date = ?", TODAY);
        jdbcTemplate.update("delete from closing_gaps");
        jdbcTemplate.update("delete from day_closing_counts");
        jdbcTemplate.update("delete from day_closing_cash");
    }

    @Test
    void exportXlsx_closedDay_keepsTheFrozenCountWhateverMovesAfterTheLock() throws Exception {
        // Arrange: 9 counted out of 10, then a movement after the lock
        lockWithOneSoapBroken();
        move(soap, "STORE", StockMovementType.INVENTORY, "-5");

        // Act
        var result = export(XLSX, tokenOf(RoleName.SELLER))
                .andExpect(status().isOk())
                .andExpect(content().contentType(ExcelHttpMessageConverter.XLSX))
                .andReturn()
                .getResponse();

        // Assert
        assertThat(result.getHeader(HttpHeaders.CONTENT_DISPOSITION)).contains("cloture-" + TODAY + ".xlsx");
        try (var workbook = new XSSFWorkbook(new ByteArrayInputStream(result.getContentAsByteArray()))) {
            assertThat(StreamSupport.stream(workbook.spliterator(), false).map(sheet -> sheet.getSheetName()))
                    .startsWith("Clôture", "Caisse", "Stock", "Articles vendus");
            var line = StreamSupport.stream(workbook.getSheet("Stock").spliterator(), false)
                    .map(DayClosingExportIT::cells)
                    .filter(cells -> cells.contains(soapName))
                    .findFirst()
                    .orElseThrow();
            assertThat(line.subList(3, 7)).containsExactly("10", "9", "-1", "Casse · flacon tombé");
        }
    }

    @Test
    void exportPdf_closedDay_printsCashStockAndSignature() throws Exception {
        // Arrange
        lockWithOneSoapBroken();

        // Act
        var bytes = export(PDF + "?date=" + TODAY, adminToken())
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_PDF))
                .andReturn()
                .getResponse()
                .getContentAsByteArray();

        // Assert
        try (var document = Loader.loadPDF(bytes)) {
            assertThat(new PDFTextStripper().getText(document))
                    .contains("Clôture du "
                            + DateTimeFormatter.ofPattern("dd/MM/yyyy").format(TODAY))
                    .contains(
                            "Clôturée par : ",
                            "Dépenses internes : ",
                            "Net du jour (ventes - dépenses) : ",
                            "Stock compté",
                            "Casse",
                            "Articles vendus",
                            "Signature : ");
        }
    }

    @Test
    void export_dayStillOpen_returns409() throws Exception {
        for (var url : List.of(XLSX, PDF)) {
            export(url, adminToken())
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.code").value("CONFLICT"));
        }
    }

    @Test
    void export_dayNeverOpened_returns409NamingIt() throws Exception {
        export(PDF + "?date=2020-01-02", adminToken())
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("La journée du 02/01/2020 n'est pas clôturée."));
    }

    @Test
    void export_dateThatIsNotADate_returns400() throws Exception {
        export(XLSX + "?date=hier", adminToken()).andExpect(status().isBadRequest());
    }

    @Test
    void export_withoutTokenOrAsDeliveryDriver_returns401Then403() throws Exception {
        for (var url : List.of(XLSX, PDF)) {
            mockMvc.perform(get(url)).andExpect(status().isUnauthorized());
            export(url, tokenOf(RoleName.DELIVERY_DRIVER)).andExpect(status().isForbidden());
        }
    }

    private ResultActions export(String url, String token) throws Exception {
        return mockMvc.perform(get(url).header(HttpHeaders.AUTHORIZATION, bearer(token)));
    }

    /** Every line counted as expected, one test article missing (broken), then the day is locked. */
    private void lockWithOneSoapBroken() throws Exception {
        var json = export(CLOSING, adminToken())
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
        var counts = new ArrayList<String>();
        for (var location : JsonPath.<List<Map<String, Object>>>read(json, "$.locations")) {
            for (var line : JsonPath.<List<Map<String, Object>>>read(location, "$.lines")) {
                counts.add(countOf(location.get("locationId"), line));
            }
        }
        save("/counts", counts);
        var cash = new ArrayList<String>();
        for (var code : List.of("STORE", "DELIVERY", "TRADE_SHOW")) {
            cash.add("{\"locationId\":\"%s\",\"counted\":0}".formatted(location(code)));
        }
        save("/cash", cash);
        mockMvc.perform(post(CLOSING + "/lock").header(HttpHeaders.AUTHORIZATION, bearer(adminToken())))
                .andExpect(status().isOk());
    }

    /** A negative quantity left by another test class is counted 0, with a reason. */
    private String countOf(Object locationId, Map<String, Object> line) {
        var expected = new BigDecimal(String.valueOf(line.get("theoretical")));
        var counted = expected.max(BigDecimal.ZERO);
        var reason = "\"OTHER\"";
        if (soap.toString().equals(line.get("articleId"))) {
            counted = expected.subtract(BigDecimal.ONE);
            reason = "\"BREAKAGE\",\"note\":\"flacon tombé\"";
        }
        return "{\"locationId\":\"%s\",\"articleId\":\"%s\",\"counted\":%s,\"reason\":%s}"
                .formatted(
                        locationId,
                        line.get("articleId"),
                        counted.toPlainString(),
                        counted.compareTo(expected) == 0 ? "null" : reason);
    }

    private void save(String path, List<String> counts) throws Exception {
        mockMvc.perform(put(CLOSING + path)
                        .header(HttpHeaders.AUTHORIZATION, bearer(adminToken()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"counts\":[%s]}".formatted(String.join(",", counts))))
                .andExpect(status().isOk());
    }

    private static List<String> cells(Row row) {
        return StreamSupport.stream(row.spliterator(), false)
                .map(FORMATTER::formatCellValue)
                .toList();
    }
}
