package org.vvs.valimbavaka.feature.sale.domain;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

/**
 * A line whose prices are fixed at the time of the sale.
 *
 * @param offered part of the quantity given away (VTE-10): it leaves the stock but is not paid
 * @param unitCost purchase cost of the article at the time of the sale (margin, COM-01 base {@code MARGIN}), if known
 */
public record PricedSaleLine(
        UUID articleId,
        BigDecimal quantity,
        BigDecimal offered,
        BigDecimal unitPrice,
        @Nullable BigDecimal unitCost) {

    private static final int DECIMALS = 2;

    /** A line entirely paid. */
    public PricedSaleLine(UUID articleId, BigDecimal quantity, BigDecimal unitPrice, @Nullable BigDecimal unitCost) {
        this(articleId, quantity, BigDecimal.ZERO, unitPrice, unitCost);
    }

    public BigDecimal paidQuantity() {
        return quantity.subtract(offered);
    }

    /** Amount of the paid quantity, before any promotion. */
    BigDecimal paidAmount() {
        return amountOf(paidQuantity());
    }

    /** Amount of the whole quantity, offered part included. */
    BigDecimal lineAmount() {
        return amountOf(quantity);
    }

    /** Value given away: with {@link #paidAmount} it always adds up to the total of the line. */
    BigDecimal offeredAmount() {
        return lineAmount().subtract(paidAmount());
    }

    private BigDecimal amountOf(BigDecimal part) {
        return unitPrice.multiply(part).setScale(DECIMALS, RoundingMode.HALF_UP);
    }
}
