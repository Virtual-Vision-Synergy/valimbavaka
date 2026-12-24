package org.vvs.valimbavaka.feature.sale.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import org.vvs.valimbavaka.core.exception.BusinessException;
import org.vvs.valimbavaka.core.exception.ConflictException;
import org.vvs.valimbavaka.shared.operation.OperationStatus;

class SaleTest {

    private static final SaleHeader HEADER = new SaleHeader(
            UUID.randomUUID(),
            LocalDate.of(2026, 11, 8),
            UUID.randomUUID(),
            UUID.randomUUID(),
            UUID.randomUUID(),
            PaymentMethod.CASH);

    @Test
    void record_twoLines_freezesThePricesAndAddsTheLineTotals() {
        // Arrange
        var soap = new PricedSaleLine(UUID.randomUUID(), new BigDecimal("3"), new BigDecimal("8500"), null);
        var cost = new BigDecimal("7000");
        var oil = new PricedSaleLine(UUID.randomUUID(), BigDecimal.ONE, new BigDecimal("12000"), cost);

        // Act
        var sut = Sale.record("VTE-0042", HEADER, List.of(soap, oil));

        // Assert
        assertThat(sut.getStatus()).isEqualTo(OperationStatus.VALIDATED);
        assertThat(sut.getLines())
                .extracting(SaleLine::getLineTotal)
                .containsExactly(new BigDecimal("25500.00"), new BigDecimal("12000.00"));
        assertThat(sut.getLines().get(1).getUnitCost()).isEqualByComparingTo("7000");
        assertThat(sut.getSubtotal()).isEqualByComparingTo("37500");
        assertThat(sut.getDiscountAmount()).isEqualByComparingTo("0");
        assertThat(sut.getTotal()).isEqualByComparingTo("37500");
        assertThat(sut.getStockLocationId()).isEqualTo(HEADER.stockLocationId());
        assertThat(sut.getPaymentMethod()).isEqualTo(PaymentMethod.CASH);
    }

    @Test
    void record_decimalQuantity_roundsTheLineTotalHalfUpToTwoDecimals() {
        // Arrange : 1,5 kg × 3 333,33 Ar = 4 999,995 Ar
        var line = new PricedSaleLine(UUID.randomUUID(), new BigDecimal("1.5"), new BigDecimal("3333.33"), null);

        // Act
        var sut = Sale.record("VTE-0043", HEADER, List.of(line));

        // Assert
        assertThat(sut.getLines().getFirst().getLineTotal()).isEqualTo(new BigDecimal("5000.00"));
        assertThat(sut.getTotal()).isEqualTo(new BigDecimal("5000.00"));
    }

    @Test
    void purchaseCost_linesWithAndWithoutCost_theLineWithoutCostBringsNoMargin() {
        // Arrange : 2 × 3 120,50 Ar + 1,5 × 1 000,005 Ar (arrondi) + une ligne sans coût
        var soap = new PricedSaleLine(
                UUID.randomUUID(), new BigDecimal("2"), new BigDecimal("8500"), new BigDecimal("3120.50"));
        var oil = new PricedSaleLine(
                UUID.randomUUID(), new BigDecimal("1.5"), new BigDecimal("4000"), new BigDecimal("1000.005"));
        var gift = new PricedSaleLine(UUID.randomUUID(), BigDecimal.ONE, new BigDecimal("500"), null);
        var sut = Sale.record("VTE-0044", HEADER, List.of(soap, oil, gift));

        // Act
        var cost = sut.purchaseCost(Map.of());

        // Assert : 6 241,00 + 1 500,0075 + 500,00 (total net de la ligne sans coût) = 8 241,0075 → 8 241,01
        assertThat(cost).isEqualTo(new SalePurchaseCost(new BigDecimal("8241.01"), true));
    }

    @Test
    void purchaseCost_costKnownSinceTheSale_isUsedWithoutRewritingTheLine() {
        // Arrange
        var line = new PricedSaleLine(UUID.randomUUID(), BigDecimal.TWO, new BigDecimal("8500"), null);
        var sut = Sale.record("VTE-0045", HEADER, List.of(line));

        // Act
        var cost = sut.purchaseCost(Map.of(line.articleId(), new BigDecimal("3000.00")));

        // Assert
        assertThat(cost).isEqualTo(new SalePurchaseCost(new BigDecimal("6000.00"), false));
        assertThat(sut.getLines().getFirst().getUnitCost()).isNull();
    }

    @Test
    void purchaseCost_discountOnALineWithoutCost_countsItsNetTotal() {
        // Arrange : 10 000 Ar moins 2 000 Ar de remise, aucun coût connu
        var line = new PricedSaleLine(UUID.randomUUID(), BigDecimal.ONE, new BigDecimal("10000"), null);
        var discount = new SaleDiscount(UUID.randomUUID(), new BigDecimal("2000"));
        var sut = Sale.record("VTE-0046", HEADER, List.of(line), discount);

        // Act
        var cost = sut.purchaseCost(Map.of());

        // Assert : la marge est nulle, jamais négative
        assertThat(cost).isEqualTo(new SalePurchaseCost(new BigDecimal("8000.00"), true));
        assertThat(sut.getTotal().subtract(cost.amount())).isEqualByComparingTo("0");
    }

    @Test
    void cancel_validatedSale_becomesCancelled() {
        // Arrange
        var sut = Sale.record("VTE-0044", HEADER, List.of(line()));

        // Act
        sut.cancel();

        // Assert
        assertThat(sut.getStatus()).isEqualTo(OperationStatus.CANCELLED);
    }

    @Test
    void cancel_alreadyCancelledSale_throwsConflict() {
        // Arrange
        var sut = Sale.record("VTE-0044", HEADER, List.of(line()));
        sut.cancel();

        // Act + Assert
        assertThatThrownBy(sut::cancel).isInstanceOf(ConflictException.class);
        assertThat(sut.getStatus()).isEqualTo(OperationStatus.CANCELLED);
    }

    private static PricedSaleLine line() {
        return new PricedSaleLine(UUID.randomUUID(), BigDecimal.ONE, new BigDecimal("8500"), null);
    }

    @Test
    void record_withDiscount_subtractsItFromTheSubtotalAndKeepsThePromotion() {
        // Arrange
        var promotionId = UUID.randomUUID();
        var line = new PricedSaleLine(UUID.randomUUID(), new BigDecimal("3"), new BigDecimal("8500"), null);

        // Act
        var sut = Sale.record("VTE-0045", HEADER, List.of(line), new SaleDiscount(promotionId, new BigDecimal("2550")));

        // Assert
        assertThat(sut.getSubtotal()).isEqualByComparingTo("25500");
        assertThat(sut.getDiscountAmount()).isEqualByComparingTo("2550.00");
        assertThat(sut.getTotal()).isEqualByComparingTo("22950");
        assertThat(sut.getPromotionId()).isEqualTo(promotionId);
    }

    @Test
    void record_discountAboveTheSubtotal_capsItSoTheTotalIsNeverNegative() {
        // Arrange
        var line = new PricedSaleLine(UUID.randomUUID(), BigDecimal.ONE, new BigDecimal("1000"), null);
        var discount = new SaleDiscount(UUID.randomUUID(), new BigDecimal("5000"));

        // Act
        var sut = Sale.record("VTE-0046", HEADER, List.of(line), discount);

        // Assert
        assertThat(sut.getDiscountAmount()).isEqualByComparingTo("1000");
        assertThat(sut.getTotal()).isEqualByComparingTo("0");
    }

    @Test
    void record_zeroDiscount_forgetsThePromotion() {
        // Arrange
        var line = new PricedSaleLine(UUID.randomUUID(), BigDecimal.ONE, new BigDecimal("1000"), null);

        // Act
        var sut = Sale.record("VTE-0047", HEADER, List.of(line), new SaleDiscount(UUID.randomUUID(), BigDecimal.ZERO));

        // Assert
        assertThat(sut.getPromotionId()).isNull();
        assertThat(sut.getTotal()).isEqualByComparingTo("1000");
    }

    @Test
    void record_discountWithoutShares_isSpreadOverTheLinesByAmount() {
        // Arrange
        var soap = new PricedSaleLine(UUID.randomUUID(), BigDecimal.ONE, new BigDecimal("10000"), null);
        var oil = new PricedSaleLine(UUID.randomUUID(), BigDecimal.ONE, new BigDecimal("30000"), null);

        // Act
        var sut = Sale.record(
                "VTE-0048", HEADER, List.of(soap, oil), new SaleDiscount(UUID.randomUUID(), new BigDecimal("4000")));

        // Assert
        assertThat(sut.getLines())
                .extracting(SaleLine::getNetTotal)
                .containsExactly(new BigDecimal("9000.00"), new BigDecimal("27000.00"));
    }

    @Test
    void record_discountOnOneArticle_onlyLowersItsNetTotal() {
        // Arrange
        var soap = new PricedSaleLine(UUID.randomUUID(), BigDecimal.ONE, new BigDecimal("10000"), null);
        var oil = new PricedSaleLine(UUID.randomUUID(), BigDecimal.ONE, new BigDecimal("20000"), null);
        var amount = new BigDecimal("5000");
        var discount = new SaleDiscount(UUID.randomUUID(), amount, Map.of(oil.articleId(), amount));

        // Act
        var sut = Sale.record("VTE-0049", HEADER, List.of(soap, oil), discount);

        // Assert
        assertThat(sut.getLines())
                .extracting(SaleLine::getNetTotal)
                .containsExactly(new BigDecimal("10000.00"), new BigDecimal("15000.00"));
    }

    @Test
    void reverse_validatedSale_becomesReversedOnTheGivenDay() {
        // Arrange
        var sut = Sale.record("VTE-0050", HEADER, List.of(line()));
        var day = sut.getBusinessDate().plusDays(1);

        // Act
        sut.reverse(day);

        // Assert
        assertThat(sut.getStatus()).isEqualTo(OperationStatus.REVERSED);
        assertThat(sut.getReversedOn()).isEqualTo(day);
    }

    @Test
    void reverse_cancelledSale_throwsConflict() {
        // Arrange
        var sut = Sale.record("VTE-0051", HEADER, List.of(line()));
        sut.cancel();
        var day = sut.getBusinessDate().plusDays(1);

        // Act + Assert
        assertThatThrownBy(() -> sut.reverse(day)).isInstanceOf(ConflictException.class);
        assertThat(sut.getReversedOn()).isNull();
    }

    @Test
    void record_offeredUnitAndPromotion_eachLineKeepsItsOwnPart() {
        // Arrange : 2 savons dont 1 offert (10 000), et une promotion de 5 000 sur l'huile seulement
        var soap = new PricedSaleLine(
                UUID.randomUUID(), new BigDecimal("2"), BigDecimal.ONE, new BigDecimal("10000"), null);
        var oil = new PricedSaleLine(UUID.randomUUID(), BigDecimal.ONE, new BigDecimal("20000"), null);
        var promotionId = UUID.randomUUID();
        var amount = new BigDecimal("5000.00");
        var lines = List.of(soap, oil);
        var discount = new SaleDiscount(promotionId, amount, Map.of(oil.articleId(), amount)).plusOffered(lines);

        // Act
        var sut = Sale.record("VTE-0052", HEADER, lines, discount);

        // Assert
        assertThat(sut.getSubtotal()).isEqualByComparingTo("40000");
        assertThat(sut.getDiscountAmount()).isEqualByComparingTo("15000");
        assertThat(sut.getTotal()).isEqualByComparingTo("25000");
        assertThat(sut.getPromotionId()).isEqualTo(promotionId);
        assertThat(sut.getLines())
                .extracting(SaleLine::getNetTotal)
                .containsExactly(new BigDecimal("10000.00"), new BigDecimal("15000.00"));
        assertThat(sut.getLines().getFirst().getOfferedQuantity()).isEqualByComparingTo("1");
    }

    @Test
    void record_specialDiscount_isSpreadOverWhatEachLineStillCosts() {
        // Arrange : savon entièrement offert, huile à 20 000 ; 2 000 accordés à la main (VTE-14)
        var soap = new PricedSaleLine(UUID.randomUUID(), BigDecimal.ONE, BigDecimal.ONE, new BigDecimal("10000"), null);
        var oil = new PricedSaleLine(UUID.randomUUID(), BigDecimal.ONE, new BigDecimal("20000"), null);
        var lines = List.of(soap, oil);
        var discount = SaleDiscount.NONE.plusOffered(lines).plusSpecial(lines, new BigDecimal("2000"));

        // Act
        var sut = Sale.record("VTE-0054", HEADER, lines, discount);

        // Assert
        assertThat(sut.getDiscountAmount()).isEqualByComparingTo("12000");
        assertThat(sut.getSpecialDiscountAmount()).isEqualByComparingTo("2000");
        assertThat(sut.getTotal()).isEqualByComparingTo("18000");
        assertThat(sut.getLines())
                .extracting(SaleLine::getNetTotal)
                .containsExactly(new BigDecimal("0.00"), new BigDecimal("18000.00"));
    }

    @Test
    void record_everythingOffered_isASaleOfZeroWithoutPromotion() {
        // Arrange
        var line = new PricedSaleLine(UUID.randomUUID(), BigDecimal.ONE, BigDecimal.ONE, new BigDecimal("8500"), null);
        var discount = SaleDiscount.NONE.plusOffered(List.of(line));

        // Act
        var sut = Sale.record("VTE-0053", HEADER, List.of(line), discount);

        // Assert
        assertThat(sut.getTotal()).isEqualByComparingTo("0");
        assertThat(sut.getPromotionId()).isNull();
        assertThat(sut.getPayments())
                .singleElement()
                .satisfies(payment -> assertThat(payment.amount()).isEqualByComparingTo("0"));
    }

    @Test
    void record_lineTotalOrSubtotalAboveTheLargestAmount_throwsBusinessException() {
        // Arrange
        var tooLarge = priced("999999999", "99999999999.99", null);
        var half = priced("1", "500000000000", null);

        // Act + Assert
        assertThatThrownBy(() -> Sale.record("VTE-0042", HEADER, List.of(tooLarge)))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("trop grand");
        assertThatThrownBy(() -> Sale.record("VTE-0042", HEADER, List.of(half, priced("1", "500000000000", null))))
                .isInstanceOf(BusinessException.class);
    }

    @Test
    void record_purchaseCostAboveTheLargestAmount_throwsBusinessException() {
        var line = priced("999999999", "1", "99999999999.99");

        assertThatThrownBy(() -> Sale.record("VTE-0042", HEADER, List.of(line))).isInstanceOf(BusinessException.class);
    }

    @Test
    void record_exactlyTheLargestAmount_isAccepted() {
        var sut = Sale.record("VTE-0042", HEADER, List.of(priced("1", "999999999999.99", null)));

        assertThat(sut.getTotal()).isEqualByComparingTo("999999999999.99");
    }

    private static PricedSaleLine priced(String quantity, String price, String cost) {
        var unitCost = cost == null ? null : new BigDecimal(cost);
        return new PricedSaleLine(UUID.randomUUID(), new BigDecimal(quantity), new BigDecimal(price), unitCost);
    }
}
