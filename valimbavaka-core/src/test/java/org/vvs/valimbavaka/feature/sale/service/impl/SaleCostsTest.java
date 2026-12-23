package org.vvs.valimbavaka.feature.sale.service.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.vvs.valimbavaka.feature.article.service.ArticleService;
import org.vvs.valimbavaka.feature.sale.domain.PaymentMethod;
import org.vvs.valimbavaka.feature.sale.domain.PricedSaleLine;
import org.vvs.valimbavaka.feature.sale.domain.Sale;
import org.vvs.valimbavaka.feature.sale.domain.SaleHeader;
import org.vvs.valimbavaka.feature.sale.domain.SalePurchaseCost;
import org.vvs.valimbavaka.feature.stock.service.SupplierReceiptService;

/** Purchase cost of the articles sold: article sheet, otherwise last supplier receipt, otherwise unknown. */
@ExtendWith(MockitoExtension.class)
class SaleCostsTest {

    private static final UUID SOAP = UUID.randomUUID();
    private static final UUID OIL = UUID.randomUUID();

    @Mock
    private ArticleService articleService;

    @Mock
    private SupplierReceiptService supplierReceiptService;

    @InjectMocks
    private SaleCosts sut;

    @Test
    void freeze_everyCostKnown_readsNothing() {
        // Arrange
        var lines = List.of(line(SOAP, "3120.50"));

        // Act + Assert
        assertThat(sut.freeze(lines)).isEqualTo(lines);
        verifyNoInteractions(articleService, supplierReceiptService);
    }

    @Test
    void freeze_costMissingOnTheSheet_takesTheLastReceiptAndLeavesTheOthersAlone() {
        // Arrange
        when(supplierReceiptService.getLastUnitCosts(List.of(OIL))).thenReturn(Map.of(OIL, new BigDecimal("14000")));

        // Act
        var frozen = sut.freeze(List.of(line(SOAP, "3120.50"), line(OIL, null)));

        // Assert
        assertThat(frozen)
                .extracting(PricedSaleLine::unitCost)
                .containsExactly(new BigDecimal("3120.50"), new BigDecimal("14000"));
    }

    @Test
    void freeze_offeredLineWithoutCost_keepsWhatIsOffered() {
        // Arrange
        when(supplierReceiptService.getLastUnitCosts(List.of(OIL))).thenReturn(Map.of(OIL, new BigDecimal("14000")));
        var line = new PricedSaleLine(OIL, new BigDecimal("2"), BigDecimal.ONE, new BigDecimal("35000"), null);

        // Act
        var frozen = sut.freeze(List.of(line)).getFirst();

        // Assert
        assertThat(frozen.offered()).isEqualByComparingTo("1");
        assertThat(frozen.unitCost()).isEqualByComparingTo("14000");
    }

    @Test
    void of_recordedLinesWithoutCost_prefersTheSheetThenTheLastReceipt() {
        // Arrange : la fiche du savon a maintenant un coût, l'huile n'a que sa réception
        var sale = sale(line(SOAP, null), line(OIL, null));
        when(supplierReceiptService.getLastUnitCosts(List.of(SOAP, OIL)))
                .thenReturn(Map.of(SOAP, new BigDecimal("9000"), OIL, new BigDecimal("14000")));
        when(articleService.getCosts(List.of(SOAP, OIL))).thenReturn(Map.of(SOAP, new BigDecimal("3000")));

        // Act + Assert
        assertThat(sut.of(sale)).isEqualTo(new SalePurchaseCost(new BigDecimal("17000.00"), false));
    }

    @Test
    void of_noCostAnywhere_isIncompleteAndEqualToTheNetTotal() {
        // Arrange
        var sale = sale(line(SOAP, null));

        // Act + Assert
        assertThat(sut.of(sale)).isEqualTo(new SalePurchaseCost(new BigDecimal("35000.00"), true));
    }

    private static PricedSaleLine line(UUID articleId, @Nullable String unitCost) {
        var cost = unitCost == null ? null : new BigDecimal(unitCost);
        return new PricedSaleLine(articleId, BigDecimal.ONE, new BigDecimal("35000"), cost);
    }

    private static Sale sale(PricedSaleLine... lines) {
        var header = new SaleHeader(
                UUID.randomUUID(),
                LocalDate.of(2026, 12, 21),
                UUID.randomUUID(),
                UUID.randomUUID(),
                UUID.randomUUID(),
                PaymentMethod.CASH);
        return Sale.record("VTE-0042", header, List.of(lines));
    }
}
