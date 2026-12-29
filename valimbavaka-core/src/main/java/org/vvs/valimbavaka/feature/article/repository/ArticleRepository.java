package org.vvs.valimbavaka.feature.article.repository;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;

import org.vvs.valimbavaka.feature.article.domain.Article;
import org.vvs.valimbavaka.feature.article.domain.ArticleType;

/** Extends {@link Repository}, not JpaRepository: no delete exposed, an article is deactivated. */
public interface ArticleRepository extends Repository<Article, UUID> {

    Article save(Article article);

    Optional<Article> findById(UUID id);

    Optional<Article> findByCode(String code);

    Optional<Article> findByBarcode(String barcode);

    boolean existsByBarcode(String barcode);

    boolean existsByBarcodeAndIdNot(String barcode, UUID id);

    boolean existsByIdAndActiveTrue(UUID id);

    /** Next number of the article code sequence (gaps are possible, a code is never reused). */
    @Query(value = "select nextval('article_code_seq')", nativeQuery = true)
    long nextCodeNumber();

    /**
     * Moves the code sequence up to {@code number} (never down) after an import used a code of the file, so that the
     * next generated code cannot collide with it.
     */
    @Query(
            value = "select setval('article_code_seq', greatest(:number, (select last_value from article_code_seq)))",
            nativeQuery = true)
    long advanceCodeSequence(long number);

    /** Case-insensitive search on code, name and barcode; empty {@code search} = all, null filters = all. */
    @Query(value = """
            select a from Article a
            where (lower(a.name) like lower(concat('%', :search, '%'))
                   or lower(a.code) like lower(concat('%', :search, '%'))
                   or a.barcode like concat('%', :search, '%'))
              and (:type is null or a.type = :type)
              and (:rangeId is null or a.rangeId = :rangeId)
              and (:supplierId is null or a.supplierId = :supplierId)
              and (:active is null or a.active = :active)
            """, countQuery = """
            select count(a) from Article a
            where (lower(a.name) like lower(concat('%', :search, '%'))
                   or lower(a.code) like lower(concat('%', :search, '%'))
                   or a.barcode like concat('%', :search, '%'))
              and (:type is null or a.type = :type)
              and (:rangeId is null or a.rangeId = :rangeId)
              and (:supplierId is null or a.supplierId = :supplierId)
              and (:active is null or a.active = :active)
            """)
    Page<Article> search(
            String search,
            @Nullable ArticleType type,
            @Nullable UUID rangeId,
            @Nullable UUID supplierId,
            @Nullable Boolean active,
            Pageable pageable);

    /** Active articles of the given types, with the same search as {@link #search} (ART-04: production selectors). */
    @Query(value = """
            select a from Article a
            where a.active = true
              and a.type in :types
              and (lower(a.name) like lower(concat('%', :search, '%'))
                   or lower(a.code) like lower(concat('%', :search, '%'))
                   or a.barcode like concat('%', :search, '%'))
            """, countQuery = """
            select count(a) from Article a
            where a.active = true
              and a.type in :types
              and (lower(a.name) like lower(concat('%', :search, '%'))
                   or lower(a.code) like lower(concat('%', :search, '%'))
                   or a.barcode like concat('%', :search, '%'))
            """)
    Page<Article> searchActiveByTypes(String search, Collection<ArticleType> types, Pageable pageable);

    /** Active articles, plus those of {@code keptIds} even deactivated, with the same search as {@link #search}. */
    @Query(value = """
            select a from Article a
            where (a.active = true or a.id in :keptIds)
              and (lower(a.name) like lower(concat('%', :search, '%'))
                   or lower(a.code) like lower(concat('%', :search, '%'))
                   or a.barcode like concat('%', :search, '%'))
            """, countQuery = """
            select count(a) from Article a
            where (a.active = true or a.id in :keptIds)
              and (lower(a.name) like lower(concat('%', :search, '%'))
                   or lower(a.code) like lower(concat('%', :search, '%'))
                   or a.barcode like concat('%', :search, '%'))
            """)
    Page<Article> searchActiveOrKept(String search, Collection<UUID> keptIds, Pageable pageable);

    /** Number of active articles of this type per range (PRO-01: what a promotion can reach). */
    @Query("""
            select new org.vvs.valimbavaka.feature.article.repository.ArticleRangeCount(a.rangeId, count(a))
            from Article a
            where a.active = true and a.type = :type
            group by a.rangeId
            """)
    List<ArticleRangeCount> countActiveByRange(ArticleType type);

    /** Active articles whose minimum threshold is above {@code threshold}, by code (STK-04: threshold alerts). */
    List<Article> findByActiveTrueAndThresholdGreaterThanOrderByCodeAsc(BigDecimal threshold);

    /** Costs of the given articles; articles without cost are left out. */
    @Query("""
            select new org.vvs.valimbavaka.feature.article.repository.ArticleCost(a.id, a.cost)
            from Article a
            where a.id in :articleIds and a.cost is not null
            """)
    List<ArticleCost> findCosts(Collection<UUID> articleIds);

    /** Articles with the given ids, active or not (TRF-04, PRO-01, ART-06); an unknown id is left out. */
    List<Article> findByIdIn(Collection<UUID> ids);

    /** Same articles, paged and sorted (ART-08: export of a selection). */
    Page<Article> findByIdIn(Collection<UUID> ids, Pageable pageable);
}
