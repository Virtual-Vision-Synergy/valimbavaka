package org.vvs.valimbavaka.feature.stock.repository;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;

import org.vvs.valimbavaka.feature.stock.domain.StockMovement;

/** Extends {@link Repository}, not JpaRepository: append-only, no update or delete is exposed. */
public interface StockMovementRepository extends Repository<StockMovement, UUID> {

    StockMovement save(StockMovement movement);

    /** Balances of the given articles, one row per article and location that ever moved. */
    @Query("""
            select new org.vvs.valimbavaka.feature.stock.repository.StockBalance(
                m.articleId, m.locationId, sum(m.quantity))
            from StockMovement m
            where m.articleId in :articleIds
            group by m.articleId, m.locationId
            """)
    List<StockBalance> balances(Collection<UUID> articleIds);

    /** Non-zero balances of every article (inactive ones included) in every location (STK-03: valuation). */
    @Query("""
            select new org.vvs.valimbavaka.feature.stock.repository.StockBalance(
                m.articleId, m.locationId, sum(m.quantity))
            from StockMovement m
            group by m.articleId, m.locationId
            having sum(m.quantity) <> 0
            """)
    List<StockBalance> nonZeroBalances();

    /** Movements of {@code [from, to[} in the given locations, summed by article, location and type (JR-04). */
    @Query("""
            select new org.vvs.valimbavaka.feature.stock.repository.StockTypeTotal(
                m.articleId, m.locationId, m.type, sum(m.quantity))
            from StockMovement m
            where m.occurredAt >= :from and m.occurredAt < :to and m.locationId in :locationIds
            group by m.articleId, m.locationId, m.type
            """)
    List<StockTypeTotal> totalsByType(Instant from, Instant to, Collection<UUID> locationIds);

    /** Movements caused by one business operation in {@code [from, to[}, summed by article, location and type (JR-08). */
    @Query("""
            select new org.vvs.valimbavaka.feature.stock.repository.StockTypeTotal(
                m.articleId, m.locationId, m.type, sum(m.quantity))
            from StockMovement m
            where m.referenceId = :referenceId and m.occurredAt >= :from and m.occurredAt < :to
            group by m.articleId, m.locationId, m.type
            """)
    List<StockTypeTotal> totalsByReference(UUID referenceId, Instant from, Instant to);

    /** Non-zero quantities left per article and location by the movements of one business operation (STK-07). */
    @Query("""
            select new org.vvs.valimbavaka.feature.stock.repository.StockBalance(
                m.articleId, m.locationId, sum(m.quantity))
            from StockMovement m
            where m.referenceId = :referenceId
            group by m.articleId, m.locationId
            having sum(m.quantity) <> 0
            """)
    List<StockBalance> balancesByReference(UUID referenceId);

    /** True when the article moved in the location strictly after {@code instant} (INV-02: count made offline). */
    boolean existsByArticleIdAndLocationIdAndOccurredAtAfter(UUID articleId, UUID locationId, Instant instant);

    /** Non-zero balances in the given locations of the movements recorded strictly before {@code before} (JR-04). */
    @Query("""
            select new org.vvs.valimbavaka.feature.stock.repository.StockBalance(
                m.articleId, m.locationId, sum(m.quantity))
            from StockMovement m
            where m.occurredAt < :before and m.locationId in :locationIds
            group by m.articleId, m.locationId
            having sum(m.quantity) <> 0
            """)
    List<StockBalance> balancesBefore(Instant before, Collection<UUID> locationIds);

    /** Last {@code INVENTORY} correction of each given article in the location; absent when never corrected (STK-07). */
    @Query("""
            select new org.vvs.valimbavaka.feature.stock.repository.LastCorrection(m.articleId, max(m.occurredAt))
            from StockMovement m
            where m.locationId = :locationId and m.articleId in :articleIds
              and m.type = org.vvs.valimbavaka.feature.stock.domain.StockMovementType.INVENTORY
            group by m.articleId
            """)
    List<LastCorrection> lastInventoryCorrections(UUID locationId, Collection<UUID> articleIds);

    /** Movements of one article, most recent first; the page gives how many (ART-06: journal of the article). */
    List<StockMovement> findByArticleIdOrderByOccurredAtDescIdDesc(UUID articleId, Pageable pageable);

    /**
     * Serialises concurrent movements on the same articles and locations until the end of the transaction. The locks
     * are taken one after the other in the order of {@code keys}: every caller must give them in the same order.
     */
    @Query(value = """
            select count(pg_advisory_xact_lock(hashtextextended(place.key, 0)) is not null)
            from (select key from unnest(cast(:keys as text[])) with ordinality as asked(key, rank) order by rank) place
            """, nativeQuery = true)
    long lockInOrder(String[] keys);

    /** Every movement of one article, most recent first, page by page (SYS-15). */
    Page<StockMovement> findAllByArticleIdOrderByOccurredAtDescIdDesc(UUID articleId, Pageable pageable);
}
