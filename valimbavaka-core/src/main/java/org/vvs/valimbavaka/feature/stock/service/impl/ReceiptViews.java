package org.vvs.valimbavaka.feature.stock.service.impl;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.stream.Collectors;

import org.springframework.stereotype.Component;

import org.vvs.valimbavaka.feature.article.service.ArticleService;
import org.vvs.valimbavaka.feature.stock.domain.SupplierReceipt;
import org.vvs.valimbavaka.feature.stock.domain.SupplierReceiptLine;
import org.vvs.valimbavaka.feature.stock.dto.RestockOrderLineRDto;
import org.vvs.valimbavaka.feature.stock.dto.SupplierReceiptRDto;
import org.vvs.valimbavaka.feature.stock.mapper.SupplierReceiptMapper;
import org.vvs.valimbavaka.feature.stock.service.RestockOrderService;

/**
 * Read view of the receipts with what they are compared to (STK-07): cost of the article sheets and quantities of the
 * restock order. One read of each for a whole page.
 */
@Component
class ReceiptViews {

    private final SupplierReceiptMapper supplierReceiptMapper;
    private final ArticleService articleService;
    private final RestockOrderService restockOrderService;

    ReceiptViews(
            SupplierReceiptMapper supplierReceiptMapper,
            ArticleService articleService,
            RestockOrderService restockOrderService) {
        this.supplierReceiptMapper = supplierReceiptMapper;
        this.articleService = articleService;
        this.restockOrderService = restockOrderService;
    }

    SupplierReceiptRDto of(SupplierReceipt receipt) {
        return of(List.of(receipt)).getFirst();
    }

    /** Same order as the given receipts. */
    List<SupplierReceiptRDto> of(List<SupplierReceipt> receipts) {
        var articleIds = receipts.stream()
                .flatMap(receipt -> receipt.getLines().stream())
                .map(SupplierReceiptLine::getArticleId)
                .collect(Collectors.toSet());
        var orderIds = receipts.stream()
                .map(SupplierReceipt::getRestockOrderId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        var costs = articleService.getCosts(articleIds);
        var ordered = restockOrderService.getOrderedLines(orderIds);
        return receipts.stream()
                .map(receipt -> supplierReceiptMapper.toRDto(receipt, costs, orderedFor(receipt, ordered)))
                .toList();
    }

    private static List<RestockOrderLineRDto> orderedFor(
            SupplierReceipt receipt, Map<UUID, List<RestockOrderLineRDto>> ordered) {
        var orderId = receipt.getRestockOrderId();
        return orderId == null ? List.of() : ordered.getOrDefault(orderId, List.of());
    }
}
