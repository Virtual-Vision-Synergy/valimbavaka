package org.vvs.valimbavaka.feature.delivery.service.impl;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.springframework.stereotype.Component;

import org.vvs.valimbavaka.feature.article.dto.ArticleRDto;
import org.vvs.valimbavaka.feature.article.service.ArticleService;
import org.vvs.valimbavaka.feature.delivery.domain.DeliveryDiscount;
import org.vvs.valimbavaka.feature.delivery.domain.DeliveryOrderLineCommand;
import org.vvs.valimbavaka.feature.promotion.domain.PromotionBasketLine;
import org.vvs.valimbavaka.feature.promotion.service.PromotionService;
import org.vvs.valimbavaka.feature.referential.service.ReferentialService;

/**
 * Discount of an order to deliver (LIV-01): the best automatic promotion open today to the delivery channel, by the
 * rule of the till (PRO-02). It is decided when the order is entered, like the prices, so the driver collects the
 * amount announced to the customer even if the promotion ends before the delivery.
 */
@Component
class DeliveryDiscounts {

    private final PromotionService promotionService;
    private final ArticleService articleService;
    private final ReferentialService referentialService;

    DeliveryDiscounts(
            PromotionService promotionService, ArticleService articleService, ReferentialService referentialService) {
        this.promotionService = promotionService;
        this.articleService = articleService;
        this.referentialService = referentialService;
    }

    /** {@link DeliveryDiscount#NONE} when no promotion reaches the lines or the delivery channel is missing. */
    DeliveryDiscount of(List<DeliveryOrderLineCommand> lines) {
        var channelId = referentialService.findSalesChannelId(DeliverySale.CHANNEL);
        if (channelId.isEmpty()) {
            return DeliveryDiscount.NONE;
        }
        var ranges = rangesOf(lines);
        var basket = lines.stream()
                .map(line -> new PromotionBasketLine(
                        line.articleId(), ranges.get(line.articleId()), line.unitPrice(), line.quantity()))
                .toList();
        var discount = promotionService.priceBasket(channelId.get(), basket);
        return new DeliveryDiscount(discount.promotionId(), discount.amount(), discount.shares());
    }

    /** Article id → range id; an article without a range is absent. */
    private Map<UUID, UUID> rangesOf(List<DeliveryOrderLineCommand> lines) {
        var ids = lines.stream().map(DeliveryOrderLineCommand::articleId).toList();
        var ranges = new HashMap<UUID, UUID>();
        for (ArticleRDto article : articleService.getArticlesByIds(ids)) {
            if (article.rangeId() != null) {
                ranges.put(article.id(), article.rangeId());
            }
        }
        return ranges;
    }
}
