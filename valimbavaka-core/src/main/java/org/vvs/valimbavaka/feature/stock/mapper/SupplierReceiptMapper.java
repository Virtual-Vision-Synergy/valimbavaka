package org.vvs.valimbavaka.feature.stock.mapper;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;

import org.vvs.valimbavaka.feature.stock.domain.SupplierReceipt;
import org.vvs.valimbavaka.feature.stock.domain.SupplierReceiptLine;
import org.vvs.valimbavaka.feature.stock.dto.ReceiptShortageRDto;
import org.vvs.valimbavaka.feature.stock.dto.RestockOrderLineRDto;
import org.vvs.valimbavaka.feature.stock.dto.SupplierReceiptLineRDto;
import org.vvs.valimbavaka.feature.stock.dto.SupplierReceiptRDto;
import org.vvs.valimbavaka.shared.operation.OperationStatus;

/** Read view of a supplier receipt (STK-06); costs rounded to the ariary cent (2 decimals, half up). */
@Component
public class SupplierReceiptMapper {

    private static final int COST_SCALE = 2;

    /**
     * @param articleCosts current cost of the article sheets, an article without cost being absent
     * @param ordered lines of the restock order taken back, empty for a free entry
     */
    public SupplierReceiptRDto toRDto(
            SupplierReceipt receipt, Map<UUID, BigDecimal> articleCosts, List<RestockOrderLineRDto> ordered) {
        var lines = receipt.getLines().stream()
                .map(line -> toLineRDto(line, articleCosts.get(line.getArticleId())))
                .toList();
        var total = lines.stream().map(SupplierReceiptLineRDto::lineCost).reduce(BigDecimal.ZERO, BigDecimal::add);
        return new SupplierReceiptRDto(
                receipt.getId(),
                receipt.getNumber(),
                receipt.getStatus(),
                receipt.getSupplierId(),
                receipt.getSupplierName(),
                receipt.getLocationId(),
                receipt.getRestockOrderId(),
                receipt.getNote(),
                receipt.getCreatedAt(),
                total.setScale(COST_SCALE, RoundingMode.HALF_UP),
                lines,
                receipt.getStatus() == OperationStatus.VALIDATED ? shortages(receipt, ordered) : List.of());
    }

    private static List<ReceiptShortageRDto> shortages(SupplierReceipt receipt, List<RestockOrderLineRDto> ordered) {
        var received = receipt.getLines().stream()
                .collect(Collectors.toMap(SupplierReceiptLine::getArticleId, SupplierReceiptLine::getQuantity));
        return ordered.stream()
                .map(line -> new ReceiptShortageRDto(
                        line.articleId(),
                        line.articleCode(),
                        line.articleName(),
                        line.quantity(),
                        received.getOrDefault(line.articleId(), BigDecimal.ZERO)))
                .filter(line -> line.receivedQuantity().compareTo(line.orderedQuantity()) < 0)
                .toList();
    }

    private static SupplierReceiptLineRDto toLineRDto(SupplierReceiptLine line, @Nullable BigDecimal articleCost) {
        var lineCost = line.getQuantity().multiply(line.getUnitCost()).setScale(COST_SCALE, RoundingMode.HALF_UP);
        return new SupplierReceiptLineRDto(
                line.getArticleId(),
                line.getArticleCode(),
                line.getArticleName(),
                line.getQuantity(),
                line.getUnitCost(),
                lineCost,
                articleCost);
    }
}
