package org.vvs.valimbavaka.feature.sale.service.impl;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.springframework.stereotype.Component;

import org.vvs.valimbavaka.core.exception.BusinessException;
import org.vvs.valimbavaka.feature.article.dto.ArticleRDto;
import org.vvs.valimbavaka.feature.article.service.ArticleService;
import org.vvs.valimbavaka.feature.promotion.domain.PromotionBasketLine;
import org.vvs.valimbavaka.feature.promotion.domain.PromotionDiscount;
import org.vvs.valimbavaka.feature.promotion.service.PromotionService;
import org.vvs.valimbavaka.feature.sale.domain.PricedSaleLine;
import org.vvs.valimbavaka.feature.sale.domain.SaleCommand;
import org.vvs.valimbavaka.feature.sale.domain.SaleDiscount;

/**
 * Discount of a sale decided by the server (PRO-02, VTE-04): the best automatic promotion of the channel on the lines
 * sold at the catalogue price, or the promo code typed by the customer if it gives at least as much. A line with an
 * agreed price is already negotiated: it is left out. A discount agreed beforehand (an order delivered, LIV-03) is
 * applied as is.
 */
@Component
class SaleDiscounts {

    private final PromotionService promotionService;
    private final ArticleService articleService;

    SaleDiscounts(PromotionService promotionService, ArticleService articleService) {
        this.promotionService = promotionService;
        this.articleService = articleService;
    }

    /**
     * The promotion applies to what is paid only; the value of what is offered (VTE-10) is added to it, then what the
     * administrator grants by hand (VTE-14).
     */
    SaleDiscount of(SaleCommand command, List<PricedSaleLine> lines) {
        var agreed = command.agreedDiscount();
        if (agreed != null) {
            return agreed;
        }
        var discount = promotion(command, lines).plusOffered(lines);
        var special = command.specialDiscount();
        return special == null ? discount : withSpecial(discount, lines, special);
    }

    /** 422 when nothing would be left to pay: an article given away is offered instead, and says so. */
    private static SaleDiscount withSpecial(SaleDiscount discount, List<PricedSaleLine> lines, BigDecimal special) {
        if (special.signum() <= 0 || special.compareTo(discount.leftOn(lines)) >= 0) {
            throw new BusinessException("La remise spéciale doit être supérieure à zéro et inférieure au net à payer.");
        }
        return discount.plusSpecial(lines, special);
    }

    /** {@link SaleDiscount#NONE} when no promotion reaches the catalogue-priced lines of the sale. */
    private SaleDiscount promotion(SaleCommand command, List<PricedSaleLine> lines) {
        var catalogued = new HashSet<UUID>();
        for (var line : command.lines()) {
            if (line.unitPrice() == null) {
                catalogued.add(line.articleId());
            }
        }
        var eligible = lines.stream()
                .filter(line -> catalogued.contains(line.articleId()))
                .filter(line -> line.paidQuantity().signum() > 0)
                .toList();
        var promoCode = command.promoCode();
        if (eligible.isEmpty() && promoCode == null) {
            return SaleDiscount.NONE;
        }
        var ranges = rangesOf(eligible);
        var basket = eligible.stream()
                .map(line -> new PromotionBasketLine(
                        line.articleId(), ranges.get(line.articleId()), line.unitPrice(), line.paidQuantity()))
                .toList();
        var discount = price(command, basket);
        return new SaleDiscount(discount.promotionId(), discount.amount(), discount.shares());
    }

    /** A sale made during a network cut keeps the promotions of the moment the customer paid (VTE-18). */
    private PromotionDiscount price(SaleCommand command, List<PromotionBasketLine> basket) {
        var channelId = command.salesChannelId();
        var promoCode = command.promoCode();
        var replay = command.replay();
        if (replay != null) {
            return promotionService.priceBasketAt(replay.enteredAt(), channelId, promoCode, basket);
        }
        return promoCode == null
                ? promotionService.priceBasket(channelId, basket)
                : promotionService.priceBasket(channelId, promoCode, basket);
    }

    /** Article id → range id; an article without a range is absent. */
    private Map<UUID, UUID> rangesOf(List<PricedSaleLine> lines) {
        if (lines.isEmpty()) {
            return Map.of();
        }
        var ids = lines.stream().map(PricedSaleLine::articleId).toList();
        var ranges = new HashMap<UUID, UUID>();
        for (ArticleRDto article : articleService.getArticlesByIds(ids)) {
            if (article.rangeId() != null) {
                ranges.put(article.id(), article.rangeId());
            }
        }
        return ranges;
    }
}
