package org.vvs.valimbavaka.feature.dayoverview.service;

import org.vvs.valimbavaka.feature.dayoverview.dto.DayPaymentsRDto;
import org.vvs.valimbavaka.feature.sale.domain.SaleFilter;

/** Money of a day by payment method, without waiting for the closing (VTE-13). */
public interface DayPaymentsService {

    /**
     * Totals of the day of the filter, today when it has none, by payment method. They follow the rules of the closing
     * cash (JR-06): a cancelled sale never counts, a credit note is taken off the day it is issued. The salon services
     * are added only without channel nor seller, since they have none. The payment method of the filter is ignored.
     * While the day is not closed, the amounts in cash are hidden from a user without {@code days.review-gaps}.
     */
    DayPaymentsRDto getPayments(SaleFilter filter);
}
