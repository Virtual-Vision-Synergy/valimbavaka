package org.vvs.valimbavaka.feature.sale.service;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

import org.vvs.valimbavaka.feature.sale.dto.SaleMethodSummaryRDto;
import org.vvs.valimbavaka.feature.sale.dto.SalePaymentTotalRDto;

/** What the sales of a business day brought in, by stock location and payment method (closing cash, JR-06). */
public interface SalePaymentService {

    /**
     * Sales of the day, validated or reversed later, minus the earlier sales refunded that day by a credit note; a
     * cancelled sale never counts. A total is negative when the refunds exceed the sales; a location and method
     * without sale nor refund is absent.
     */
    List<SalePaymentTotalRDto> getPaymentTotals(LocalDate day);

    /**
     * The same money by payment method only (VTE-13), the sales and the refunds apart, with the number of sales; for
     * one channel or one seller when given. A method without sale nor refund is absent.
     */
    List<SaleMethodSummaryRDto> getMethodSummary(LocalDate day, @Nullable UUID salesChannelId, @Nullable UUID sellerId);
}
