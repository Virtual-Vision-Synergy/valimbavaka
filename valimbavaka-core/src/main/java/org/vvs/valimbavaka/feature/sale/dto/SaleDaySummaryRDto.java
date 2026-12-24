package org.vvs.valimbavaka.feature.sale.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * What was sold on one business day (VTE-07) and what came back that day from sales of earlier days (VTE-12), kept
 * apart. All the figures follow the filters, cancelled sales left out; {@code sellers} lists every seller of the day,
 * whatever the filters.
 *
 * @param amount net amount of the sales of the day
 * @param returnedAmount what the credit notes of the day gave back on sales of earlier days, positive
 * @param netAmount {@code amount - returnedAmount}: the turnover of the dashboard and of the sales book
 */
public record SaleDaySummaryRDto(
        LocalDate businessDate,
        BigDecimal quantity,
        BigDecimal amount,
        List<SoldArticleRDto> articles,
        BigDecimal returnedQuantity,
        BigDecimal returnedAmount,
        List<SoldArticleRDto> returnedArticles,
        BigDecimal netAmount,
        List<SaleDaySellerRDto> sellers) {}
