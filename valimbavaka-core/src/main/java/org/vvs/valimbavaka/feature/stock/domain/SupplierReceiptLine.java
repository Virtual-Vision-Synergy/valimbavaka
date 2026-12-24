package org.vvs.valimbavaka.feature.stock.domain;

import java.math.BigDecimal;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** Received article, quantity and unit cost; the article is referenced by id, its code and name are copied. */
@Embeddable
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class SupplierReceiptLine {

    @Column(name = "article_id", nullable = false, updatable = false)
    private UUID articleId;

    @Column(name = "article_code", nullable = false, updatable = false, length = 20)
    private String articleCode;

    @Column(name = "article_name", nullable = false, updatable = false, length = 120)
    private String articleName;

    @Column(name = "quantity", nullable = false, precision = 12, scale = 3)
    private BigDecimal quantity;

    @Column(name = "unit_cost", nullable = false, precision = 14, scale = 2)
    private BigDecimal unitCost;

    static SupplierReceiptLine of(SupplierReceiptLineCommand command) {
        var line = new SupplierReceiptLine();
        line.articleId = command.articleId();
        line.articleCode = command.articleCode();
        line.articleName = command.articleName();
        line.quantity = command.quantity();
        line.unitCost = command.unitCost();
        return line;
    }

    /** Same article with the corrected quantity and cost (STK-07). */
    SupplierReceiptLine corrected(BigDecimal newQuantity, BigDecimal newUnitCost) {
        return of(new SupplierReceiptLineCommand(articleId, articleCode, articleName, newQuantity, newUnitCost));
    }

    boolean holds(BigDecimal otherQuantity, BigDecimal otherUnitCost) {
        return quantity.compareTo(otherQuantity) == 0 && unitCost.compareTo(otherUnitCost) == 0;
    }
}
