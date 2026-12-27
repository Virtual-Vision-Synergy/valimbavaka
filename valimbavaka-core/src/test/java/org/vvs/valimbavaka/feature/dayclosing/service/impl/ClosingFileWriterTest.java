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
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.vvs.valimbavaka.feature.dayclosing.domain.ClosingCountStatus;
import org.vvs.valimbavaka.feature.dayclosing.dto.ClosingCashLineRDto;
import org.vvs.valimbavaka.feature.dayclosing.dto.ClosingCashRDto;
import org.vvs.valimbavaka.feature.sale.dto.SaleDaySummaryRDto;
import org.vvs.valimbavaka.feature.sale.dto.SoldArticleRDto;
import org.vvs.valimbavaka.feature.withdrawal.domain.WithdrawalStatus;
import org.vvs.valimbavaka.feature.withdrawal.dto.WithdrawalPreparationRDto;
import org.vvs.valimbavaka.shared.excel.ExcelExporter;
import org.vvs.valimbavaka.shared.excel.PdfExporter;
import org.vvs.valimbavaka.shared.excel.config.ExcelProperties;

/** VTE-12: articles given back printed apart; JR-16: the file says the same thing of the till as the screen. */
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
                .contains("Ventes, remboursements déduits : 1 923 961,90 Ar")
                .contains("Total : 670,215 article(s) · 1 947 961,90 Ar")
                .contains("Articles rendus, vendus un autre jour", "Total : 2 article(s) · 24 000 Ar")
                .contains("Ventes du jour moins les retours : 1 923 961,90 Ar");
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

    @Test
    void pdf_servicesOfTheDay_saysTheirMoneyIsCounted() throws IOException {
        // Arrange
        var data = data(List.of(), "0");
        when(data.cash().servicesCount()).thenReturn(2);
        when(data.cash().servicesTotal()).thenReturn(new BigDecimal("40000"));

        // Act
        var text = text(sut.pdf(data));

        // Assert
        assertThat(text)
                .contains("Prestations du salon : 2 · 40 000 Ar (en plus des ventes, comprises dans les encaissements)")
                .doesNotContain("hors caisse");
    }

    @Test
    void files_preparedCashPutBack_showItApartFromTheWithdrawals() throws IOException {
        // Arrange: 48 000 in the morning, 5 000 handed over, 15 000 put back, 58 000 expected
        var data = data(List.of(), "0", till("-1000", "monnaie", "0", preparation(WithdrawalStatus.CANCELLED)));

        // Act
        var row = tillRow(sut.xlsx(data));

        // Assert
        assertThat(row)
                .containsExactly(
                        "Boutique",
                        48000.0,
                        0.0,
                        0.0,
                        5000.0,
                        15000.0,
                        58000.0,
                        57000.0,
                        -1000.0,
                        28000.0,
                        29000.0,
                        0.0);
    }

    @Test
    void pdf_gapAndPreparation_printsTheExplanationAndWhatBecameOfTheMoney() throws IOException {
        // Arrange
        var data = data(List.of(), "0", till("-1000", "monnaie", "20000", preparation(WithdrawalStatus.CANCELLED)));

        // Act
        var text = text(sut.pdf(data));

        // Assert
        assertThat(text)
                .contains("Pas encore remis la veille, Boutique : 20 000 Ar, compris dans le fond du matin")
                .contains("Écart de caisse, Boutique : -1 000 Ar · monnaie")
                .contains("Décaissement préparé, Boutique : DEC-0011 · 29 000 Ar · annulé");
    }

    @Test
    void pdf_nothingToSayOfTheTill_addsNoRemark() throws IOException {
        assertThat(text(sut.pdf(data(List.of(), "0", till("0", null, "0", null)))))
                .doesNotContain("Pas encore remis", "Écart de caisse, ", "Décaissement préparé");
    }

    private static ClosingExportData data(List<SoldArticleRDto> returned, String net, ClosingCashLineRDto... tills) {
        var cash = mock(ClosingCashRDto.class);
        when(cash.locations()).thenReturn(List.of(tills));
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

    private static ClosingCashLineRDto till(
            String gap, @Nullable String note, String carriedOver, @Nullable WithdrawalPreparationRDto preparation) {
        var expected = new BigDecimal("58000");
        return new ClosingCashLineRDto(
                UUID.randomUUID(),
                "STORE",
                "Boutique",
                expected,
                BigDecimal.ZERO,
                BigDecimal.ZERO,
                new BigDecimal("-10000"),
                new BigDecimal("15000"),
                new BigDecimal("48000"),
                new BigDecimal(carriedOver),
                BigDecimal.ZERO,
                expected.add(new BigDecimal(gap)),
                new BigDecimal("28000"),
                null,
                new BigDecimal("29000"),
                preparation,
                BigDecimal.ZERO,
                new BigDecimal(gap),
                null,
                ClosingCountStatus.EXPLAINED,
                true,
                note);
    }

    private static WithdrawalPreparationRDto preparation(WithdrawalStatus status) {
        return new WithdrawalPreparationRDto(
                UUID.randomUUID(),
                "DEC-0011",
                UUID.randomUUID(),
                new BigDecimal("29000"),
                status,
                "Hanta Rakoto",
                Instant.parse("2026-12-29T14:00:00Z"));
    }

    /** The cells of the shop in the sheet of the cash, as text or numbers. */
    private static List<Object> tillRow(byte[] xlsx) throws IOException {
        try (var workbook = new XSSFWorkbook(new ByteArrayInputStream(xlsx))) {
            return StreamSupport.stream(workbook.getSheet("Caisse").spliterator(), false)
                    .map(row -> StreamSupport.stream(row.spliterator(), false)
                            .<Object>map(cell -> cell.getCellType() == CellType.NUMERIC
                                    ? cell.getNumericCellValue()
                                    : cell.toString())
                            .toList())
                    .filter(cells -> cells.contains("Boutique"))
                    .findFirst()
                    .orElseThrow();
        }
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
