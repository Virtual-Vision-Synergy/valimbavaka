package org.vvs.valimbavaka.feature.stock.service.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

import java.io.IOException;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.text.PDFTextStripper;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.vvs.valimbavaka.core.exception.ConflictException;
import org.vvs.valimbavaka.feature.article.domain.ArticleUnit;
import org.vvs.valimbavaka.feature.stock.domain.RestockOrderStatus;
import org.vvs.valimbavaka.feature.stock.dto.RestockOrderLineRDto;
import org.vvs.valimbavaka.feature.stock.dto.RestockOrderRDto;
import org.vvs.valimbavaka.feature.stock.dto.RestockOrderWDto;
import org.vvs.valimbavaka.feature.stock.mapper.RestockOrderMapper;
import org.vvs.valimbavaka.feature.stock.service.RestockOrderFile;
import org.vvs.valimbavaka.feature.stock.service.RestockOrderService;
import org.vvs.valimbavaka.shared.excel.PdfExporter;
import org.vvs.valimbavaka.shared.excel.config.ExcelProperties;

/** STK-05: PDF of the draft and of a generated order. */
@ExtendWith(MockitoExtension.class)
class RestockOrderDocumentServiceImplTest {

    /** 22:30 UTC: already the 22nd in Antananarivo. */
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-21T22:30:00Z"), ZoneOffset.UTC);

    private static final ExcelProperties PROPERTIES = new ExcelProperties(
            200,
            new ExcelProperties.Column(40, 2),
            new ExcelProperties.Format("dd/mm/yyyy", "dd/mm/yyyy hh:mm"),
            ZoneId.of("Indian/Antananarivo"));

    @Mock
    private RestockOrderService restockOrderService;

    private RestockOrderDocumentServiceImpl sut;

    @BeforeEach
    void setUp() {
        var exporter = new PdfExporter(PROPERTIES, CLOCK);
        sut = new RestockOrderDocumentServiceImpl(restockOrderService, new RestockOrderMapper(), exporter, CLOCK);
    }

    @Test
    void renderDraft_selectedArticles_printsTheLinesMarkedAsADraftOfTheDay() throws IOException {
        // Arrange
        var request = new RestockOrderWDto(List.of(UUID.randomUUID()));
        when(restockOrderService.previewLines(request)).thenReturn(List.of(line("Huiles Ravo", 7)));

        // Act
        var file = sut.renderDraft(request);

        // Assert
        assertThat(file.filename()).isEqualTo("bon-reapprovisionnement-brouillon-2026-12-22.pdf");
        assertThat(textOf(file))
                .contains("BROUILLON")
                .contains("Brouillon établi le 22/12/2026")
                .contains("ART-0031")
                .contains("Savon noir 100 g")
                .contains("12,5")
                .contains("Huiles Ravo")
                .contains("1 article(s) à commander")
                .doesNotContain("BR-");
    }

    @Test
    void renderDraft_nothingUnderThreshold_propagatesTheConflict() {
        // Arrange
        var request = new RestockOrderWDto(null);
        when(restockOrderService.previewLines(request)).thenThrow(new ConflictException("Aucun article"));

        // Act + Assert
        assertThatThrownBy(() -> sut.renderDraft(request)).isInstanceOf(ConflictException.class);
    }

    @Test
    void renderOrder_generatedOrder_isNamedAfterItsReferenceAndIsNotADraft() throws IOException {
        // Arrange
        var id = UUID.randomUUID();
        var createdAt = Instant.parse("2026-12-20T08:00:00Z");
        var order =
                new RestockOrderRDto(id, "BR-000012", RestockOrderStatus.PENDING, createdAt, List.of(line(null, null)));
        when(restockOrderService.getRestockOrderById(id)).thenReturn(order);

        // Act
        var file = sut.renderOrder(id);

        // Assert
        assertThat(file.filename()).isEqualTo("BR-000012.pdf");
        assertThat(textOf(file))
                .contains("Référence BR-000012")
                .contains("20/12/2026")
                .contains("Fabrication interne")
                .doesNotContainIgnoringCase("brouillon");
    }

    private static RestockOrderLineRDto line(@Nullable String supplierName, @Nullable Integer leadTimeDays) {
        return new RestockOrderLineRDto(
                1,
                UUID.randomUUID(),
                "ART-0031",
                "Savon noir 100 g",
                ArticleUnit.PIECE,
                new BigDecimal("12.5"),
                new BigDecimal("40"),
                new BigDecimal("30"),
                supplierName == null ? null : UUID.randomUUID(),
                supplierName,
                leadTimeDays,
                leadTimeDays == null ? null : LocalDate.of(2026, 12, 29));
    }

    private static String textOf(RestockOrderFile file) throws IOException {
        try (var document = Loader.loadPDF(file.content().getContentAsByteArray())) {
            return new PDFTextStripper().getText(document);
        }
    }
}
