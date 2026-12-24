package org.vvs.valimbavaka.feature.shooting.domain;

import java.math.BigDecimal;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import org.vvs.valimbavaka.core.exception.BusinessException;
import org.vvs.valimbavaka.shared.text.FrenchNumbers;

/**
 * One article taken out for a shooting. Code and name are copied when the exit is recorded, so that the exit stays
 * readable even if the article sheet changes later; the article itself is referenced by id (no JPA association).
 */
@Embeddable
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ShootingItem {

    @Column(name = "article_id", nullable = false, updatable = false)
    private UUID articleId;

    @Column(name = "article_code", nullable = false, updatable = false, length = 20)
    private String articleCode;

    @Column(name = "article_name", nullable = false, updatable = false, length = 120)
    private String articleName;

    /** Positive quantity taken out (the stock movement carries the negative sign). */
    @Column(name = "quantity", nullable = false, updatable = false, precision = 12, scale = 3)
    private BigDecimal quantity;

    /** Back in the stock so far (SRV-05). */
    @Column(name = "returned_quantity", nullable = false, precision = 12, scale = 3)
    private BigDecimal returnedQuantity = BigDecimal.ZERO;

    /** Broken during the shooting: never back in the stock (SRV-05). */
    @Column(name = "broken_quantity", nullable = false, precision = 12, scale = 3)
    private BigDecimal brokenQuantity = BigDecimal.ZERO;

    /** Lost during the shooting: never back in the stock (SRV-05). */
    @Column(name = "lost_quantity", nullable = false, precision = 12, scale = 3)
    private BigDecimal lostQuantity = BigDecimal.ZERO;

    public static ShootingItem of(UUID articleId, String articleCode, String articleName, BigDecimal quantity) {
        var item = new ShootingItem();
        item.articleId = articleId;
        item.articleCode = articleCode;
        item.articleName = articleName;
        item.quantity = quantity;
        return item;
    }

    /** Quantity still out: neither returned, broken nor lost. */
    public BigDecimal remaining() {
        return quantity.subtract(returnedQuantity).subtract(brokenQuantity).subtract(lostQuantity);
    }

    /** 422 when more comes back, breaks or gets lost than what is still out. */
    void settle(ShootingSettlement settlement) {
        if (settlement.total().compareTo(remaining()) > 0) {
            throw new BusinessException("%s : %s encore dehors, impossible d'en rendre %s."
                    .formatted(articleName, plain(remaining()), plain(settlement.total())));
        }
        returnedQuantity = returnedQuantity.add(settlement.returned());
        brokenQuantity = brokenQuantity.add(settlement.broken());
        lostQuantity = lostQuantity.add(settlement.lost());
    }

    private static String plain(BigDecimal quantity) {
        return FrenchNumbers.number(quantity);
    }
}
