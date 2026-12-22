package org.vvs.valimbavaka.feature.sale.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * What was sold on one business day (VTE-07). {@code articles}, {@code quantity} and {@code amount} follow the
 * filters, cancelled sales left out; {@code sellers} lists every seller of the day, whatever the filters.
 */
public record SaleDaySummaryRDto(
        LocalDate businessDate,
        BigDecimal quantity,
        BigDecimal amount,
        List<SoldArticleRDto> articles,
        List<SaleDaySellerRDto> sellers) {}
