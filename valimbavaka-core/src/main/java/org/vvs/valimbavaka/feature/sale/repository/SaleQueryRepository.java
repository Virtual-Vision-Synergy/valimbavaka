package org.vvs.valimbavaka.feature.sale.repository;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;

import org.vvs.valimbavaka.feature.sale.domain.Sale;
import org.vvs.valimbavaka.feature.sale.domain.SaleFilter;

/**
 * Read side of the sales (VTE-07): the list is paged on the ids, then the page is read with its lines in one query
 * (no N+1, no collection fetch paged in memory). Read only: no save, no delete (JNL-02). VTE-08 adds the per-channel
 * totals.
 */
public interface SaleQueryRepository extends Repository<Sale, UUID> {

    /** Ids of the sales of one business day; the day of the filter is ignored, its {@code null} criteria = all. */
    @Query(value = """
            select s.id from Sale s
            where s.businessDate = :businessDate
              and (:#{#filter.salesChannelId} is null or s.salesChannelId = :#{#filter.salesChannelId})
              and (:#{#filter.sellerId} is null or s.sellerId = :#{#filter.sellerId})
              and (:#{#filter.paymentMethod} is null
                or exists (select 1 from s.payments p where p.paymentMethod = :#{#filter.paymentMethod}))
            """, countQuery = """
            select count(s) from Sale s
            where s.businessDate = :businessDate
              and (:#{#filter.salesChannelId} is null or s.salesChannelId = :#{#filter.salesChannelId})
              and (:#{#filter.sellerId} is null or s.sellerId = :#{#filter.sellerId})
              and (:#{#filter.paymentMethod} is null
                or exists (select 1 from s.payments p where p.paymentMethod = :#{#filter.paymentMethod}))
            """)
    Page<UUID> searchIds(LocalDate businessDate, SaleFilter filter, Pageable pageable);

    /** Sales with their lines, in no particular order. */
    @Query("select distinct s from Sale s left join fetch s.lines where s.id in :ids")
    List<Sale> findWithLinesByIdIn(Collection<UUID> ids);

    @Query("""
            select s.id from Sale s
            where s.id in :ids
              and s.status <> org.vvs.valimbavaka.shared.operation.OperationStatus.VALIDATED
            """)
    Set<UUID> findCancelledIds(Collection<UUID> ids);

    /** Quantity and net amount per article of the sales of a day, cancelled ones left out; {@code null} = all. */
    @Query("""
            select new org.vvs.valimbavaka.feature.sale.repository.SoldArticleTotal(
                l.articleId, sum(l.quantity), sum(l.netTotal))
            from Sale s join s.lines l
            where s.businessDate = :businessDate
              and s.status <> org.vvs.valimbavaka.shared.operation.OperationStatus.CANCELLED
              and (:salesChannelId is null or s.salesChannelId = :salesChannelId)
              and (:sellerId is null or s.sellerId = :sellerId)
            group by l.articleId
            """)
    List<SoldArticleTotal> soldArticles(LocalDate businessDate, @Nullable UUID salesChannelId, @Nullable UUID sellerId);

    /**
     * Quantity and net amount per article given back on a day by the credit notes on sales of earlier days (VTE-12);
     * {@code null} = all. A sale credited on its own day is cancelled: it is neither sold nor given back.
     */
    @Query("""
            select new org.vvs.valimbavaka.feature.sale.repository.SoldArticleTotal(
                l.articleId, sum(l.quantity), sum(l.netTotal))
            from Sale s join s.lines l
            where s.reversedOn = :day
              and (:salesChannelId is null or s.salesChannelId = :salesChannelId)
              and (:sellerId is null or s.sellerId = :sellerId)
            group by l.articleId
            """)
    List<SoldArticleTotal> returnedArticles(LocalDate day, @Nullable UUID salesChannelId, @Nullable UUID sellerId);

    /** Sellers credited with a sale of the day, whatever its status, or with a sale given back that day. */
    @Query("""
            select distinct s.sellerId from Sale s
            where (s.businessDate = :businessDate or s.reversedOn = :businessDate) and s.sellerId is not null
            """)
    List<UUID> sellerIds(LocalDate businessDate);

    /**
     * Net turnover and number of sales per channel over the business days {@code [from, to]}: the sales of these days,
     * minus those reversed within the period, whatever their own day; a credit note takes no sale off the count.
     */
    @Query("""
            select new org.vvs.valimbavaka.feature.sale.repository.ChannelSalesTotal(
                s.salesChannelId,
                sum(case when s.businessDate between :from and :to then s.total else 0bd end)
                    - sum(case when s.reversedOn between :from and :to then s.total else 0bd end),
                count(case when s.businessDate between :from and :to then s.id end))
            from Sale s
            where s.status <> org.vvs.valimbavaka.shared.operation.OperationStatus.CANCELLED
              and (s.businessDate between :from and :to or s.reversedOn between :from and :to)
            group by s.salesChannelId
            """)
    List<ChannelSalesTotal> totalsByChannel(LocalDate from, LocalDate to);
}
