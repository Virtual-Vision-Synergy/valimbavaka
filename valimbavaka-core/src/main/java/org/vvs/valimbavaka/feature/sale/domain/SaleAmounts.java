package org.vvs.valimbavaka.feature.sale.domain;

import java.math.BigDecimal;

import org.vvs.valimbavaka.core.exception.BusinessException;

/**
 * Largest amount a sale can hold (VTE-12): well under the 17 whole digits of the columns, so that the sums of a day
 * and the commissions computed from it fit too. A typing error is refused with a message instead of failing in the
 * database.
 */
final class SaleAmounts {

    static final BigDecimal MAX = new BigDecimal("999999999999.99");

    private SaleAmounts() {}

    /** 422 when the total of a line, its purchase cost or the total of the sale is above {@link #MAX}. */
    static void requireStorable(BigDecimal amount) {
        if (amount.compareTo(MAX) > 0) {
            throw new BusinessException(
                    "Le montant est trop grand pour une vente : vérifiez les quantités et les prix.");
        }
    }
}
