package org.vvs.valimbavaka.feature.delivery.service.impl;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import org.springframework.data.domain.Page;
import org.springframework.stereotype.Component;

import org.vvs.valimbavaka.feature.article.dto.ArticleRDto;
import org.vvs.valimbavaka.feature.article.service.ArticleService;
import org.vvs.valimbavaka.feature.delivery.domain.DeliveryOrder;
import org.vvs.valimbavaka.feature.delivery.domain.DeliveryOrderLine;
import org.vvs.valimbavaka.feature.delivery.dto.DeliveryOrderRDto;
import org.vvs.valimbavaka.feature.delivery.mapper.DeliveryMapper;
import org.vvs.valimbavaka.feature.sale.service.SaleQueryService;

/**
 * Orders as shown on screen: the names of their articles and whether their sale still counts are read once for all the
 * orders (JR-10).
 */
@Component
class DeliveryOrderAssembler {

    private final DeliveryMapper deliveryMapper;
    private final ArticleService articleService;
    private final SaleQueryService saleQueryService;

    DeliveryOrderAssembler(
            DeliveryMapper deliveryMapper, ArticleService articleService, SaleQueryService saleQueryService) {
        this.deliveryMapper = deliveryMapper;
        this.articleService = articleService;
        this.saleQueryService = saleQueryService;
    }

    DeliveryOrderRDto toRDto(DeliveryOrder order) {
        var orders = List.of(order);
        return toRDto(order, cancelledSales(orders), articleNames(orders));
    }

    Page<DeliveryOrderRDto> toRDtos(Page<DeliveryOrder> orders) {
        var cancelledSales = cancelledSales(orders.getContent());
        var articleNames = articleNames(orders.getContent());
        return orders.map(order -> toRDto(order, cancelledSales, articleNames));
    }

    private DeliveryOrderRDto toRDto(DeliveryOrder order, Set<UUID> cancelledSales, Map<UUID, String> articleNames) {
        var saleId = order.getSaleId();
        return deliveryMapper.toRDto(order, saleId != null && cancelledSales.contains(saleId), articleNames);
    }

    private Set<UUID> cancelledSales(Collection<DeliveryOrder> orders) {
        var saleIds = orders.stream()
                .map(DeliveryOrder::getSaleId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        return saleQueryService.findCancelledIds(saleIds);
    }

    private Map<UUID, String> articleNames(Collection<DeliveryOrder> orders) {
        var articleIds = orders.stream()
                .flatMap(order -> order.getLines().stream())
                .map(DeliveryOrderLine::getArticleId)
                .collect(Collectors.toSet());
        return articleIds.isEmpty()
                ? Map.of()
                : articleService.getArticlesByIds(articleIds).stream()
                        .collect(Collectors.toMap(ArticleRDto::id, ArticleRDto::name));
    }
}
