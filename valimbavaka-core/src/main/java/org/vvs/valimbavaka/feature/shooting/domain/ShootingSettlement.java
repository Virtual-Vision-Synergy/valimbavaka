package org.vvs.valimbavaka.feature.shooting.domain;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * What became of a quantity of one article taken out (SRV-05).
 *
 * @param returned back in the stock
 * @param broken out of the stock for good, broken during the shooting
 * @param lost out of the stock for good, never found again
 */
public record ShootingSettlement(UUID articleId, BigDecimal returned, BigDecimal broken, BigDecimal lost) {

    /** Everything comes back. */
    public static ShootingSettlement allReturned(UUID articleId, BigDecimal quantity) {
        return new ShootingSettlement(articleId, quantity, BigDecimal.ZERO, BigDecimal.ZERO);
    }

    public BigDecimal total() {
        return returned.add(broken).add(lost);
    }
}
