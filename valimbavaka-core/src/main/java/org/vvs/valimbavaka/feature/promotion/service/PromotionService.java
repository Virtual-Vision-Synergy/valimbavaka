package org.vvs.valimbavaka.feature.promotion.service;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

import org.vvs.valimbavaka.feature.promotion.domain.PromotionBasketLine;
import org.vvs.valimbavaka.feature.promotion.domain.PromotionDiscount;
import org.vvs.valimbavaka.feature.promotion.domain.PromotionStatus;
import org.vvs.valimbavaka.feature.promotion.dto.PromotionRDto;
import org.vvs.valimbavaka.feature.promotion.dto.PromotionWDto;
import org.vvs.valimbavaka.shared.dto.PageQuery;
import org.vvs.valimbavaka.shared.dto.PageResponse;

/** Promotion referential (PRO-01); the till (PRO-02, VTE-04) reads the promotions through this interface. */
public interface PromotionService {

    /**
     * Paged list (PRO-04), searchable on name and code; {@code status} null = every status. Sort white list:
     * {@code startsOn} (default, descending), {@code endsOn}, {@code name}, {@code createdAt}.
     */
    PageResponse<PromotionRDto> getPromotions(PageQuery query, @Nullable PromotionStatus status);

    PromotionRDto getPromotionById(UUID promotionId);

    /**
     * Promotions active today (Antananarivo) that reach this article (ART-06): whole catalogue, its range
     * ({@code rangeId}, null if none) or the article itself; closest end first. Usage limit not considered.
     */
    List<PromotionRDto> getActivePromotionsFor(UUID articleId, @Nullable UUID rangeId);

    /**
     * Automatic promotions (no code) usable today (Antananarivo) on at least one channel: active period and usage
     * limit not reached; closest end first (PRO-02). Used by the sale form so the till can show the discount.
     */
    List<PromotionRDto> getAutomaticPromotions();

    /**
     * Discount of the best automatic promotion for a basket sold on a channel today (PRO-02): among the automatic
     * promotions active on that channel, the one that gives the customer the largest discount (the earliest end,
     * then the name, on a tie); no accumulation. {@link PromotionDiscount#NONE} if the basket is empty or no
     * promotion reaches it. The server decides the discount of a sale with this method.
     */
    PromotionDiscount priceBasket(UUID salesChannelId, List<PromotionBasketLine> lines);

    /**
     * Promotion of a promo code typed at the till (VTE-04), checked for the channel of the sale; the code is read
     * without case and surrounding spaces. 404 if no promotion has this code; 422 if it is not valid today
     * (Antananarivo), does not apply on the channel or has reached its usage limit.
     */
    PromotionRDto getPromotionByCode(String code, UUID salesChannelId);

    /**
     * Discount of a basket when the customer gives a promo code (VTE-04): the code is checked as in
     * {@link #getPromotionByCode} and must give a discount on the basket (422 otherwise). One promotion per sale,
     * no accumulation: if an automatic promotion of the channel gives strictly more, it wins (the code is then not
     * used); on a tie the code wins. The server decides the discount of a sale with this method.
     */
    PromotionDiscount priceBasket(UUID salesChannelId, String code, List<PromotionBasketLine> lines);

    /**
     * Discount of a basket sold during a network cut and received later (VTE-18): same rules as {@code priceBasket},
     * with the promotions as they were at {@code soldAt}, even if they have ended or been stopped since. The customer
     * has already paid: the usage limit of the code is not checked. A moment in the future (till set wrong) is now.
     */
    PromotionDiscount priceBasketAt(
            Instant soldAt, UUID salesChannelId, @Nullable String code, List<PromotionBasketLine> lines);

    /**
     * Creates a promotion after checking its period, value, targets and channels (422) and the uniqueness of its
     * code (409); traced in the journal.
     */
    PromotionRDto createPromotion(PromotionWDto request);

    /**
     * Ends a scheduled or active promotion at once: no sale carries it any more, past sales keep their discount. Its
     * code stays reserved. 404 if unknown, 409 if it has already ended.
     */
    PromotionRDto stopPromotion(UUID promotionId);

    /**
     * Counts one use of the promotion for a sale that carries it (PRO-03), in the caller's transaction. The check of
     * the usage limit and the increment are one atomic statement: two simultaneous sales cannot go past the limit.
     * Throws {@code ConflictException} (409) if the limit was reached in the meantime, {@code NotFoundException} if
     * the promotion does not exist.
     */
    void recordUsage(UUID promotionId);

    /**
     * Counts one use of a promotion agreed beforehand (order entered while it applied, delivered later, LIV-03), even
     * past its usage limit. No effect on an unknown promotion.
     */
    void recordAgreedUsage(UUID promotionId);

    /**
     * Gives back the use counted by {@link #recordUsage} when the sale is cancelled (PRO-03); the counter never goes
     * below zero. No effect on an unknown promotion.
     */
    void releaseUsage(UUID promotionId);
}
