package org.vvs.valimbavaka.feature.dayclosing.service.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;
import java.util.stream.StreamSupport;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.vvs.valimbavaka.feature.dayclosing.dto.ClosingCashRDto;
import org.vvs.valimbavaka.feature.sale.dto.SaleDaySummaryRDto;
import org.vvs.valimbavaka.feature.sale.dto.SoldArticleRDto;
import org.vvs.valimbavaka.shared.excel.ExcelExporter;
import org.vvs.valimbavaka.shared.excel.PdfExporter;
import org.vvs.valimbavaka.shared.excel.config.ExcelProperties;

/** VTE-12: the articles given back are printed apart, and the net of the day is the one of the header. */
class ClosingFileWriterTest {

    private static final LocalDate DAY = LocalDate.of(2026, 12, 29);
    private static final ExcelProperties PROPERTIES = new ExcelProperties(
            200,
            new ExcelProperties.Column(40, 2),
            new ExcelProperties.Format("dd/mm/yyyy", "dd/mm/yyyy hh:mm"),
            ZoneId.of("Indian/Antananarivo"));
    private static final SoldArticleRDto CLAY = article("Argile verte", "670.215", "1947961.90");
    private static final SoldArticleRDto OIL = article("Huile de coco", "2", "24000");

    private ClosingFileWriter sut;

    @BeforeEach
    void setUp() {
        sut = new ClosingFileWriter(
                new ExcelExporter(PROPERTIES), new PdfExporter(PROPERTIES, Clock.system(PROPERTIES.timeZone())));
    }

    @Test
    void pdf_earlierSaleCreditedThatDay_printsTheReturnsApartWithTheNet() throws IOException {
        // Act
        var text = text(sut.pdf(data(List.of(OIL), "1923961.90")));

        // Assert
        assertThat(text)
                .contains("Ventes, remboursements déduits : 1 923 961,9 Ar")
                .contains("Total : 670,215 article(s) · 1 947 961,9 Ar")
                .contains("Articles rendus, vendus un autre jour", "Total : 2 article(s) · 24 000 Ar")
                .contains("Ventes du jour moins les retours : 1 923 961,9 Ar");
    }

    @Test
    void pdf_nothingGivenBack_doesNotMentionReturns() throws IOException {
        assertThat(text(sut.pdf(data(List.of(), "1947961.90")))).doesNotContain("rendus", "retours");
    }

    @Test
    void xlsx_returnsOnlyHaveASheetWhenThereAreSome() throws IOException {
        assertThat(sheets(sut.xlsx(data(List.of(), "1947961.90"))))
                .containsExactly("Clôture", "Caisse", "Stock", "Articles vendus");
        assertThat(sheets(sut.xlsx(data(List.of(OIL), "1923961.90"))))
                .containsExactly("Clôture", "Caisse", "Stock", "Articles vendus", "Articles rendus");
    }

    private static ClosingExportData data(List<SoldArticleRDto> returned, String net) {
        var cash = mock(ClosingCashRDto.class);
        when(cash.locations()).thenReturn(List.of());
        when(cash.salesTotal()).thenReturn(new BigDecimal(net));
        when(cash.expensesTotal()).thenReturn(BigDecimal.ZERO);
        when(cash.netTotal()).thenReturn(new BigDecimal(net));
        var sales = new SaleDaySummaryRDto(
                DAY,
                CLAY.quantity(),
                CLAY.amount(),
                List.of(CLAY),
                sum(returned.stream().map(SoldArticleRDto::quantity).toList()),
                sum(returned.stream().map(SoldArticleRDto::amount).toList()),
                returned,
                new BigDecimal(net),
                List.of());
        return new ClosingExportData(DAY, Instant.parse("2026-12-29T15:00:00Z"), "Miora", cash, List.of(), sales);
    }

    private static BigDecimal sum(List<BigDecimal> values) {
        return values.stream().reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private static SoldArticleRDto article(String name, String quantity, String amount) {
        return new SoldArticleRDto(
                UUID.randomUUID(), "ART-0001", name, new BigDecimal(quantity), new BigDecimal(amount));
    }

    private static String text(byte[] pdf) throws IOException {
        try (var document = Loader.loadPDF(pdf)) {
            return new PDFTextStripper().getText(document);
        }
    }

    private static List<String> sheets(byte[] xlsx) throws IOException {
        try (var workbook = new XSSFWorkbook(new ByteArrayInputStream(xlsx))) {
            return StreamSupport.stream(workbook.spliterator(), false)
                    .map(Sheet::getSheetName)
                    .toList();
        }
    }
}
