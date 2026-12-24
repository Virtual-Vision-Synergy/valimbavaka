package org.vvs.valimbavaka.feature.sale.domain;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

import org.jspecify.annotations.Nullable;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** Article, quantity and prices of a sale line, frozen when the sale is recorded; the article is referenced by id. */
@Embeddable
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class SaleLine {

    @Column(name = "article_id", nullable = false, updatable = false)
    private UUID articleId;

    @Column(name = "quantity", nullable = false, updatable = false, precision = 12, scale = 3)
    private BigDecimal quantity;

    /** Part of the quantity given away (VTE-10): out of the stock, not paid. */
    @Column(name = "offered_quantity", nullable = false, updatable = false, precision = 12, scale = 3)
    private BigDecimal offeredQuantity;

    @Column(name = "unit_price", nullable = false, updatable = false, precision = 19, scale = 2)
    private BigDecimal unitPrice;

    @Column(name = "unit_cost", updatable = false, precision = 19, scale = 2)
    private @Nullable BigDecimal unitCost;

    @Column(name = "line_total", nullable = false, updatable = false, precision = 19, scale = 2)
    private BigDecimal lineTotal;

    /** Line total minus its part of the discount of the sale: the net totals add up to the total of the sale. */
    @Column(name = "net_total", nullable = false, updatable = false, precision = 19, scale = 2)
    private BigDecimal netTotal;

    /** The line total is the unit price times the quantity, rounded half up to 2 decimals. */
    static SaleLine of(PricedSaleLine line) {
        var saleLine = new SaleLine();
        saleLine.articleId = line.articleId();
        saleLine.quantity = line.quantity();
        saleLine.offeredQuantity = line.offered();
        saleLine.unitPrice = line.unitPrice().setScale(2, RoundingMode.HALF_UP);
        saleLine.unitCost = line.unitCost();
        saleLine.lineTotal = saleLine.unitPrice.multiply(line.quantity()).setScale(2, RoundingMode.HALF_UP);
        saleLine.netTotal = saleLine.lineTotal;
        SaleAmounts.requireStorable(saleLine.lineTotal);
        if (saleLine.unitCost != null) {
            SaleAmounts.requireStorable(saleLine.unitCost.multiply(line.quantity()));
        }
        return saleLine;
    }

    /** Takes the part of the discount of the sale that falls on this line; only while the sale is being recorded. */
    void discountBy(BigDecimal share) {
        netTotal = lineTotal.subtract(share);
    }
}
