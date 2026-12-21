package org.vvs.valimbavaka.feature.report.repository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.jspecify.annotations.Nullable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;

import org.vvs.valimbavaka.feature.sale.domain.Sale;

/**
 * Read side of the reports (RPT-01): sales aggregated in SQL, never loaded in memory, over the business days
 * {@code [from, to]}; a {@code null} channel = all channels. Read only.
 *
 * <p>Turnover of a period = net amounts of its sales (validated, or reversed later) minus the net amounts of the sales
 * reversed within the period, whatever their own day: a closed day never changes. A credit note takes no sale off the
 * count, and a cancelled sale counts nowhere. The amount of a line is always its net total, so the lines, the ranges
 * and the articles add up to the turnover of the sales.
 */
public interface ReportSaleRepository extends Repository<Sale, UUID> {

    /** Number of articles of the ranking; the {@code limit} of {@link #topArticles} has the same value. */
    int RANKING_SIZE = 10;

    /** Net turnover and number of sales. */
    @Query("""
            select new org.vvs.valimbavaka.feature.report.repository.SalesTotal(
                sum(case when s.businessDate between :from and :to then s.total else 0bd end)
                    - sum(case when s.reversedOn between :from and :to then s.total else 0bd end),
                count(case when s.businessDate between :from and :to then s.id end))
            from Sale s
            where s.status <> org.vvs.valimbavaka.shared.operation.OperationStatus.CANCELLED
              and (s.businessDate between :from and :to or s.reversedOn between :from and :to)
              and (:salesChannelId is null or s.salesChannelId = :salesChannelId)
            """)
    SalesTotal totals(LocalDate from, LocalDate to, @Nullable UUID salesChannelId);

    /** Net turnover of the articles of one range and number of sales with at least one such line. */
    @Query("""
            select new org.vvs.valimbavaka.feature.report.repository.SalesTotal(
                sum(case when s.businessDate between :from and :to then l.netTotal else 0bd end)
                    - sum(case when s.reversedOn between :from and :to then l.netTotal else 0bd end),
                count(distinct case when s.businessDate between :from and :to then s.id end))
            from Sale s
            join s.lines l
            join Article a on a.id = l.articleId
            where s.status <> org.vvs.valimbavaka.shared.operation.OperationStatus.CANCELLED
              and (s.businessDate between :from and :to or s.reversedOn between :from and :to)
              and a.rangeId = :rangeId
              and (:salesChannelId is null or s.salesChannelId = :salesChannelId)
            """)
    SalesTotal totalsByRange(LocalDate from, LocalDate to, @Nullable UUID salesChannelId, UUID rangeId);

    /** Amount of the sales of each business day, credit notes not deducted; a {@code null} range = every range. */
    @Query("""
            select new org.vvs.valimbavaka.feature.report.repository.DailyRevenue(s.businessDate, sum(l.netTotal))
            from Sale s
            join s.lines l
            join Article a on a.id = l.articleId
            where s.businessDate between :from and :to
              and s.status <> org.vvs.valimbavaka.shared.operation.OperationStatus.CANCELLED
              and (:rangeId is null or a.rangeId = :rangeId)
              and (:salesChannelId is null or s.salesChannelId = :salesChannelId)
            group by s.businessDate
            """)
    List<DailyRevenue> dailySales(LocalDate from, LocalDate to, @Nullable UUID salesChannelId, @Nullable UUID rangeId);

    /** Amount of the credit notes of each business day, to take off {@link #dailySales} of the same day. */
    @Query("""
            select new org.vvs.valimbavaka.feature.report.repository.DailyRevenue(s.reversedOn, sum(l.netTotal))
            from Sale s
            join s.lines l
            join Article a on a.id = l.articleId
            where s.reversedOn between :from and :to
              and (:rangeId is null or a.rangeId = :rangeId)
              and (:salesChannelId is null or s.salesChannelId = :salesChannelId)
            group by s.reversedOn
            """)
    List<DailyRevenue> dailyReversals(
            LocalDate from, LocalDate to, @Nullable UUID salesChannelId, @Nullable UUID rangeId);

    /** Net turnover of every product range in one query; the articles without a range make one row without id. */
    @Query("""
            select new org.vvs.valimbavaka.feature.report.repository.RangeRevenue(
                pr.id, pr.code, pr.label,
                sum(case when s.businessDate between :from and :to then l.netTotal else 0bd end)
                    - sum(case when s.reversedOn between :from and :to then l.netTotal else 0bd end))
            from Sale s
            join s.lines l
            join Article a on a.id = l.articleId
            left join ProductRange pr on pr.id = a.rangeId
            where s.status <> org.vvs.valimbavaka.shared.operation.OperationStatus.CANCELLED
              and (s.businessDate between :from and :to or s.reversedOn between :from and :to)
              and (:salesChannelId is null or s.salesChannelId = :salesChannelId)
            group by pr.id, pr.code, pr.label
            """)
    List<RangeRevenue> revenueByRange(LocalDate from, LocalDate to, @Nullable UUID salesChannelId);

    /**
     * Best-selling articles of the period (RPT-05), biggest net turnover first, cut in the database ({@code limit} =
     * {@link #RANKING_SIZE}, keep both in step); quantity and cost are net of the credit notes too, and an article
     * whose returns cover its sales is left out. Ties are broken by the name then the code: the order is stable.
     */
    @Query("""
            select new org.vvs.valimbavaka.feature.report.repository.ArticleSales(
                a.id, a.code, a.name,
                sum(case when s.businessDate between :from and :to then l.quantity else 0bd end)
                    - sum(case when s.reversedOn between :from and :to then l.quantity else 0bd end),
                sum(case when s.businessDate between :from and :to then l.netTotal else 0bd end)
                    - sum(case when s.reversedOn between :from and :to then l.netTotal else 0bd end),
                sum(case when s.businessDate between :from and :to then l.quantity * l.unitCost else 0bd end)
                    - sum(case when s.reversedOn between :from and :to then l.quantity * l.unitCost else 0bd end),
                count(l.articleId), count(l.unitCost))
            from Sale s
            join s.lines l
            join Article a on a.id = l.articleId
            where s.status <> org.vvs.valimbavaka.shared.operation.OperationStatus.CANCELLED
              and (s.businessDate between :from and :to or s.reversedOn between :from and :to)
              and (:rangeId is null or a.rangeId = :rangeId)
              and (:salesChannelId is null or s.salesChannelId = :salesChannelId)
            group by a.id, a.code, a.name
            having sum(case when s.businessDate between :from and :to then l.quantity else 0bd end)
                - sum(case when s.reversedOn between :from and :to then l.quantity else 0bd end) > 0
            order by sum(case when s.businessDate between :from and :to then l.netTotal else 0bd end)
                - sum(case when s.reversedOn between :from and :to then l.netTotal else 0bd end) desc,
                a.name, a.code
            limit 10
            """)
    List<ArticleSales> topArticles(LocalDate from, LocalDate to, @Nullable UUID salesChannelId, @Nullable UUID rangeId);

    /** Net turnover of each article sold or returned: their sum is the turnover the ranking is taken from. */
    @Query("""
            select sum(case when s.businessDate between :from and :to then l.netTotal else 0bd end)
                - sum(case when s.reversedOn between :from and :to then l.netTotal else 0bd end)
            from Sale s
            join s.lines l
            join Article a on a.id = l.articleId
            where s.status <> org.vvs.valimbavaka.shared.operation.OperationStatus.CANCELLED
              and (s.businessDate between :from and :to or s.reversedOn between :from and :to)
              and (:rangeId is null or a.rangeId = :rangeId)
              and (:salesChannelId is null or s.salesChannelId = :salesChannelId)
            group by a.id
            """)
    List<BigDecimal> revenueByArticle(
            LocalDate from, LocalDate to, @Nullable UUID salesChannelId, @Nullable UUID rangeId);

    /** Net turnover and number of sales of each seller (DSH-01); sales without a seller are left out. */
    @Query("""
            select new org.vvs.valimbavaka.feature.report.repository.SellerSales(
                s.sellerId,
                sum(case when s.businessDate between :from and :to then s.total else 0bd end)
                    - sum(case when s.reversedOn between :from and :to then s.total else 0bd end),
                count(case when s.businessDate between :from and :to then s.id end))
            from Sale s
            where s.status <> org.vvs.valimbavaka.shared.operation.OperationStatus.CANCELLED
              and (s.businessDate between :from and :to or s.reversedOn between :from and :to)
              and s.sellerId is not null
            group by s.sellerId
            """)
    List<SellerSales> revenueBySeller(LocalDate from, LocalDate to);

    /** Label of a sales channel (the export of the report prints the filter it applied, RPT-06). */
    @Query("select c.label from SalesChannel c where c.id = :id")
    Optional<String> salesChannelLabel(UUID id);

    /** Label of a product range (the export of the report prints the filter it applied, RPT-06). */
    @Query("select r.label from ProductRange r where r.id = :id")
    Optional<String> productRangeLabel(UUID id);
}
