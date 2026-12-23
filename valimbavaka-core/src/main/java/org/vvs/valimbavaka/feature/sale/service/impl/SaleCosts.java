package org.vvs.valimbavaka.feature.sale.service.impl;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.springframework.stereotype.Component;

import org.vvs.valimbavaka.feature.article.service.ArticleService;
import org.vvs.valimbavaka.feature.sale.domain.PricedSaleLine;
import org.vvs.valimbavaka.feature.sale.domain.Sale;
import org.vvs.valimbavaka.feature.sale.domain.SaleLine;
import org.vvs.valimbavaka.feature.sale.domain.SalePurchaseCost;
import org.vvs.valimbavaka.feature.stock.service.SupplierReceiptService;

/**
 * Purchase cost of the articles sold (client decision of 21/12/2026): the cost of the article sheet, otherwise the unit
 * cost of its last validated supplier receipt. Every read covers all the articles of the sale at once.
 */
@Component
class SaleCosts {

    private final ArticleService articleService;
    private final SupplierReceiptService supplierReceiptService;

    SaleCosts(ArticleService articleService, SupplierReceiptService supplierReceiptService) {
        this.articleService = articleService;
        this.supplierReceiptService = supplierReceiptService;
    }

    /** Lines of a sale being recorded: a line without a cost on the article sheet takes the last receipt cost. */
    List<PricedSaleLine> freeze(List<PricedSaleLine> lines) {
        var missing = lines.stream()
                .filter(line -> line.unitCost() == null)
                .map(PricedSaleLine::articleId)
                .toList();
        if (missing.isEmpty()) {
            return lines;
        }
        var costs = supplierReceiptService.getLastUnitCosts(missing);
        return lines.stream().map(line -> withCost(line, costs)).toList();
    }

    /** Cost of a recorded sale: a line frozen without cost is resolved with today's knowledge, never rewritten. */
    SalePurchaseCost of(Sale sale) {
        var missing = sale.getLines().stream()
                .filter(line -> line.getUnitCost() == null)
                .map(SaleLine::getArticleId)
                .toList();
        if (missing.isEmpty()) {
            return sale.purchaseCost(Map.of());
        }
        var costs = new HashMap<UUID, BigDecimal>(supplierReceiptService.getLastUnitCosts(missing));
        costs.putAll(articleService.getCosts(missing));
        return sale.purchaseCost(costs);
    }

    private static PricedSaleLine withCost(PricedSaleLine line, Map<UUID, BigDecimal> costs) {
        return line.unitCost() != null
                ? line
                : new PricedSaleLine(
                        line.articleId(),
                        line.quantity(),
                        line.offered(),
                        line.unitPrice(),
                        costs.get(line.articleId()));
    }
}
