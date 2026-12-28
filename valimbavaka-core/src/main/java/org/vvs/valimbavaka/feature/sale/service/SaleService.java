package org.vvs.valimbavaka.feature.sale.service;

import java.time.Instant;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

import org.vvs.valimbavaka.feature.sale.domain.SaleCommand;
import org.vvs.valimbavaka.feature.sale.domain.SalePurchaseCost;
import org.vvs.valimbavaka.feature.sale.dto.SaleFormRDto;
import org.vvs.valimbavaka.feature.sale.dto.SalePromotionRDto;
import org.vvs.valimbavaka.feature.sale.dto.SaleRDto;
import org.vvs.valimbavaka.feature.sale.dto.SaleWDto;

/**
 * Sales (VTE-01). {@link #record} is the port of the other features (an order delivered becomes a sale of the
 * delivery channel, LIV-03); the stock leaves through {@code StockMovementService}, never directly.
 */
public interface SaleService {

    /**
     * Records a validated sale in today's opened business day: prices frozen from the article sheets (or from the
     * command), stock taken out of the location of the channel ({@code SALE} movements), journal line and
     * {@code SaleRecordedEvent}, all or nothing. 409 if today is not opened or the location lacks stock; 422 if the
     * channel or the seller is unknown or inactive, if there is no line or more than 100, if an article appears
     * twice, is not an active finished product with a price (a finished product is enough with an agreed price), or
     * if a quantity is not positive; 404 if an article is unknown. A {@code null} seller credits nobody (LIV-03: order
     * entered by the administrator). Must be called in a transaction.
     */
    SaleRDto record(SaleCommand command);

    /**
     * Hot cancellation of a validated sale (JNL-02), port of the undo of a delivery (LIV-05): the sale becomes
     * {@code CANCELLED}, its articles go back into the location they left ({@code RETURN} movements referencing the
     * sale), a {@code CANCEL} line is added to the journal and {@code SaleCancelledEvent} is published, all or
     * nothing. 404 if the sale is unknown; 409 if it is no longer validated or if its business day is not the opened
     * day any more. Must be called in a transaction.
     */
    SaleRDto cancel(UUID saleId, String reason);

    /**
     * Reversal of a validated sale by a credit note (FAC-04), dated the opened business day. A sale of that day is
     * cancelled as {@link #cancel} does. A sale of an earlier day becomes {@code REVERSED} at the date of the opened
     * day and its own day does not change: the articles come back into the location they left ({@code RETURN}
     * movements of the opened day), the use of the promotion is given back, a {@code REVERSE} line is added to the
     * journal and {@code SaleCancelledEvent} is published, all or nothing. 404 if the sale is unknown; 409 if it is no
     * longer validated or if no day is opened today. Must be called in a transaction.
     */
    SaleRDto reverse(UUID saleId, String reason);

    /**
     * Sale entered at the counter: {@link #record} with the current prices of the articles. A request already recorded
     * under the same key returns its sale as it is now, whatever the day and the time elapsed (VTE-12): a till that
     * lost the answer can send it again without selling twice.
     *
     * @param requestKey {@code Idempotency-Key} of the request, {@code null} without one
     * @param enteredAt when the sale was entered if it waited for the network (VTE-18): it gets the promotions of that
     *     moment and a difference with the displayed total is journaled; {@code null} for a sale made now
     */
    SaleRDto createSale(SaleWDto request, @Nullable UUID requestKey, @Nullable Instant enteredAt);

    /** 404 if the sale is unknown. */
    SaleRDto getSaleById(UUID saleId);

    /**
     * Purchase cost of the goods sold (margin of the sale, COM-02): sum of quantity × unit cost frozen on the lines. A
     * line frozen without cost is resolved at each reading (article sheet, otherwise last supplier receipt), never
     * rewritten; without any cost it brings no margin and the result is incomplete. 404 if the sale is unknown.
     */
    SalePurchaseCost getPurchaseCost(UUID saleId);

    /** Channels, active sellers and sellable articles with their stock, for the sale form. */
    SaleFormRDto getForm();

    /**
     * Promotion of the promo code typed at the till (VTE-04) with the sellable articles it reaches, so that the
     * till can show the discount before the sale; the server recomputes it when the sale is recorded. 404 if the
     * code is unknown; 422 if it is not valid today, does not apply on the channel or has reached its limit.
     */
    SalePromotionRDto getPromoCode(String code, UUID salesChannelId);
}
