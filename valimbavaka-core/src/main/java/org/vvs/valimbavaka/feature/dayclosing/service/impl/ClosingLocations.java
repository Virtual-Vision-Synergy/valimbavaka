package org.vvs.valimbavaka.feature.dayclosing.service.impl;

import java.util.List;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.vvs.valimbavaka.feature.referential.dto.StockLocationRDto;
import org.vvs.valimbavaka.feature.referential.service.ReferentialService;
import org.vvs.valimbavaka.shared.dto.PageQuery;

/** Points of sale of the closing, shared by the stock reconciliation (JR-04) and the cash (JR-06). */
final class ClosingLocations {

    /** Codes of the stock location referential (SYS-05), in display order; the warehouse sells nothing. */
    static final List<String> CODES = List.of("STORE", "DELIVERY", "TRADE_SHOW");

    private static final PageQuery ALL = new PageQuery(1, 100, null, "code", null);

    private ClosingLocations() {}

    /** Active locations among the three reconciled ones, in display order. */
    static List<StockLocationRDto> active(ReferentialService referentialService) {
        var byCode = referentialService.getStockLocations(ALL).items().stream()
                .filter(location -> CODES.contains(location.code()))
                .collect(Collectors.toMap(StockLocationRDto::code, Function.identity()));
        return CODES.stream().map(byCode::get).filter(Objects::nonNull).toList();
    }
}
