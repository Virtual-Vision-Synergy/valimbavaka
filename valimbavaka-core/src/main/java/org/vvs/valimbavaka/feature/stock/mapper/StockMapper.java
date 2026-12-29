package org.vvs.valimbavaka.feature.stock.mapper;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.springframework.stereotype.Component;

import org.vvs.valimbavaka.feature.article.dto.ArticleRDto;
import org.vvs.valimbavaka.feature.referential.dto.StockLocationRDto;
import org.vvs.valimbavaka.feature.stock.dto.StockExportRDto;
import org.vvs.valimbavaka.feature.stock.dto.StockLocationQuantityRDto;
import org.vvs.valimbavaka.feature.stock.dto.StockRDto;
import org.vvs.valimbavaka.security.CurrentPermissions;
import org.vvs.valimbavaka.security.json.PurchaseCost;

/** Builds the stock view of an article from its sheet, the active locations and its balances per location. */
@Component
public class StockMapper {

    private static final int MONEY_SCALE = 2;
    private static final String DEACTIVATED = " (Désactivé)";

    /** @param balances quantity per location id; a location absent from the map holds zero */
    public StockRDto toRDto(ArticleRDto article, List<StockLocationRDto> locations, Map<UUID, BigDecimal> balances) {
        var quantities = locations.stream()
                .map(location -> new StockLocationQuantityRDto(
                        location.id(),
                        location.code(),
                        location.label(),
                        balances.getOrDefault(location.id(), BigDecimal.ZERO),
                        balances.containsKey(location.id())))
                .toList();
        var total =
                quantities.stream().map(StockLocationQuantityRDto::quantity).reduce(BigDecimal.ZERO, BigDecimal::add);
        return new StockRDto(
                article.id(),
                article.code(),
                article.name(),
                article.rangeId(),
                article.unit(),
                article.threshold(),
                article.cost(),
                total,
                quantities);
    }

    /**
     * Line of the stock report; the value is rounded to the hundredth, {@code null} without purchase cost or for a
     * seller. The name of an article that is no longer {@code active} says so.
     */
    public StockExportRDto toExportRDto(StockRDto stock, boolean active) {
        var cost = CurrentPermissions.has(PurchaseCost.READ_COST) ? stock.cost() : null;
        return new StockExportRDto(
                stock.code(),
                active ? stock.name() : stock.name() + DEACTIVATED,
                stock.unit().label(),
                quantityAt(stock, "WAREHOUSE"),
                quantityAt(stock, "STORE"),
                quantityAt(stock, "DELIVERY"),
                quantityAt(stock, "TRADE_SHOW"),
                stock.total(),
                stock.threshold(),
                cost == null ? null : stock.total().multiply(cost).setScale(MONEY_SCALE, RoundingMode.HALF_UP));
    }

    private static BigDecimal quantityAt(StockRDto stock, String locationCode) {
        return stock.locations().stream()
                .filter(location -> location.code().equals(locationCode))
                .map(StockLocationQuantityRDto::quantity)
                .findFirst()
                .orElse(BigDecimal.ZERO);
    }
}
