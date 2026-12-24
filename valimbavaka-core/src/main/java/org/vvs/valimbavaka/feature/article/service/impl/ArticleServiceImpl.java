package org.vvs.valimbavaka.feature.article.service.impl;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import org.vvs.valimbavaka.core.exception.BusinessException;
import org.vvs.valimbavaka.core.exception.ConflictException;
import org.vvs.valimbavaka.core.exception.NotFoundException;
import org.vvs.valimbavaka.feature.article.domain.Article;
import org.vvs.valimbavaka.feature.article.domain.ArticleDetails;
import org.vvs.valimbavaka.feature.article.domain.ArticleFilter;
import org.vvs.valimbavaka.feature.article.domain.ArticleUnit;
import org.vvs.valimbavaka.feature.article.domain.ProductionUsage;
import org.vvs.valimbavaka.feature.article.dto.ArticleExportRDto;
import org.vvs.valimbavaka.feature.article.dto.ArticleRDto;
import org.vvs.valimbavaka.feature.article.dto.ArticleWDto;
import org.vvs.valimbavaka.feature.article.mapper.ArticleMapper;
import org.vvs.valimbavaka.feature.article.repository.ArticleCost;
import org.vvs.valimbavaka.feature.article.repository.ArticleRepository;
import org.vvs.valimbavaka.feature.article.service.ArticleService;
import org.vvs.valimbavaka.feature.article.service.ArticleStockCheck;
import org.vvs.valimbavaka.feature.journal.domain.JournalAction;
import org.vvs.valimbavaka.feature.journal.service.JournalService;
import org.vvs.valimbavaka.shared.dto.PageQuery;
import org.vvs.valimbavaka.shared.dto.PageResponse;
import org.vvs.valimbavaka.shared.dto.SortDirection;
import org.vvs.valimbavaka.shared.text.FrenchNumbers;

@Service
@Transactional(readOnly = true)
public class ArticleServiceImpl implements ArticleService {

    private static final Logger log = LoggerFactory.getLogger(ArticleServiceImpl.class);

    private static final String RESOURCE_TYPE = "ARTICLE";
    private static final String BARCODE_ALREADY_USED = "Un article avec ce code-barres existe déjà.";
    private static final String FRACTIONAL_STOCK =
            "Le stock de cet article n'est pas entier : corrigez-le par un inventaire avant de le compter à la pièce.";
    private static final String STALE_VERSION =
            "L'article a été modifié entre-temps : rechargez la fiche puis réessayez.";
    private static final String NOT_AN_INPUT =
            "Seules les matières premières et les semi-finis peuvent entrer en production.";
    private static final String NOT_AN_OUTPUT = "Seuls les produits finis peuvent sortir de production.";
    private static final Set<String> SORT_FIELDS = Set.of("createdAt", "code", "name", "type", "price");

    private final ArticleRepository articleRepository;
    private final ArticleMapper articleMapper;
    private final JournalService journalService;
    private final ArticleReferenceChecker referenceChecker;
    private final ArticleStockCheck stockCheck;

    public ArticleServiceImpl(
            ArticleRepository articleRepository,
            ArticleMapper articleMapper,
            JournalService journalService,
            ArticleReferenceChecker referenceChecker,
            ArticleStockCheck stockCheck) {
        this.articleRepository = articleRepository;
        this.articleMapper = articleMapper;
        this.journalService = journalService;
        this.referenceChecker = referenceChecker;
        this.stockCheck = stockCheck;
    }

    @Override
    public PageResponse<ArticleRDto> getArticles(PageQuery query, ArticleFilter filter) {
        var pageable = query.toPageable(SORT_FIELDS, "createdAt", SortDirection.DESC);
        return PageResponse.from(search(query, filter, pageable).map(articleMapper::toRDto));
    }

    @Override
    public PageResponse<ArticleExportRDto> getExportableArticles(PageQuery query, ArticleFilter filter) {
        var pageable = query.toPageable(SORT_FIELDS, "code", SortDirection.ASC);
        var ids = filter.ids();
        var page = ids == null || ids.isEmpty()
                ? search(query, filter, pageable)
                : articleRepository.findByIdIn(Set.copyOf(ids), pageable);
        return PageResponse.from(page.map(articleMapper::toExportRDto));
    }

    @Override
    public ArticleRDto getArticleById(UUID articleId) {
        return articleMapper.toRDto(findArticle(articleId));
    }

    @Override
    public boolean isActiveArticle(UUID articleId) {
        return articleRepository.existsByIdAndActiveTrue(articleId);
    }

    @Override
    public List<ArticleRDto> getArticlesByIds(Collection<UUID> articleIds) {
        if (articleIds.isEmpty()) {
            return List.of();
        }
        return articleRepository.findByIdIn(Set.copyOf(articleIds)).stream()
                .map(articleMapper::toRDto)
                .toList();
    }

    @Override
    public Map<UUID, BigDecimal> getCosts(Collection<UUID> articleIds) {
        return articleRepository.findCosts(articleIds).stream()
                .collect(Collectors.toMap(ArticleCost::articleId, ArticleCost::cost));
    }

    @Override
    public List<ArticleRDto> getArticlesWithThreshold() {
        return articleRepository.findByActiveTrueAndThresholdGreaterThanOrderByCodeAsc(BigDecimal.ZERO).stream()
                .map(articleMapper::toRDto)
                .toList();
    }

    @Override
    public PageResponse<ArticleRDto> getProductionArticles(PageQuery query, ProductionUsage usage) {
        var pageable = query.toPageable(SORT_FIELDS, "name", SortDirection.ASC);
        var page = articleRepository.searchActiveByTypes(query.searchTerm(), usage.types(), pageable);
        return PageResponse.from(page.map(articleMapper::toRDto));
    }

    @Override
    public ArticleRDto requireProductionArticle(UUID articleId, ProductionUsage usage) {
        var article = findArticle(articleId);
        if (!article.isActive()) {
            throw new BusinessException("Article désactivé, inutilisable en production : " + article.getCode());
        }
        if (!usage.accepts(article.getType())) {
            throw new BusinessException(usage == ProductionUsage.INPUT ? NOT_AN_INPUT : NOT_AN_OUTPUT);
        }
        return articleMapper.toRDto(article);
    }

    @Override
    @Transactional
    public ArticleRDto createArticle(ArticleWDto request) {
        referenceChecker.check(request, null);
        var details = toDetails(request);
        if (details.barcode() != null && articleRepository.existsByBarcode(details.barcode())) {
            throw new ConflictException(BARCODE_ALREADY_USED);
        }
        var code = "ART-%04d".formatted(articleRepository.nextCodeNumber());
        Article saved = articleRepository.save(Article.create(code, details));
        journalService.record(
                JournalAction.CREATE, RESOURCE_TYPE, saved.getId(), "Création de l'article " + saved.label());
        log.info("Article {} créé", saved.getId());
        return articleMapper.toRDto(saved);
    }

    @Override
    @Transactional
    public ArticleRDto updateArticle(UUID articleId, ArticleWDto request) {
        Article article = findArticle(articleId);
        if (request.version() != null && request.version() != article.getVersion()) {
            throw new ConflictException(STALE_VERSION);
        }
        referenceChecker.check(request, article.getSupplierId());
        requireWholeStock(article, request.unit());
        var details = toDetails(request);
        if (details.barcode() != null && articleRepository.existsByBarcodeAndIdNot(details.barcode(), articleId)) {
            throw new ConflictException(BARCODE_ALREADY_USED);
        }
        if (article.update(details)) {
            journalService.record(
                    JournalAction.UPDATE, RESOURCE_TYPE, articleId, "Modification de l'article " + article.label());
        }
        return articleMapper.toRDto(article);
    }

    @Override
    @Transactional
    public ArticleRDto changeCost(UUID articleId, BigDecimal cost) {
        Article article = findArticle(articleId);
        if (article.changeCost(cost)) {
            journalService.record(
                    JournalAction.UPDATE,
                    RESOURCE_TYPE,
                    articleId,
                    "Coût d'achat de l'article %s : %s".formatted(article.label(), FrenchNumbers.ariary(cost)));
        }
        return articleMapper.toRDto(article);
    }

    @Override
    @Transactional
    public ArticleRDto setActive(UUID articleId, boolean active) {
        Article article = findArticle(articleId);
        if (article.isActive() == active) {
            return articleMapper.toRDto(article);
        }
        if (active) {
            article.activate();
        } else {
            article.deactivate();
        }
        String action = active ? "Activation de l'article " : "Désactivation de l'article ";
        journalService.record(JournalAction.UPDATE, RESOURCE_TYPE, articleId, action + article.label());
        log.info("Article {} {}", articleId, active ? "activé" : "désactivé");
        return articleMapper.toRDto(article);
    }

    private Page<Article> search(PageQuery query, ArticleFilter filter, Pageable pageable) {
        return articleRepository.search(
                query.searchTerm(), filter.type(), filter.rangeId(), filter.supplierId(), filter.active(), pageable);
    }

    private void requireWholeStock(Article article, ArticleUnit newUnit) {
        var switched = newUnit == ArticleUnit.PIECE && article.getUnit() != ArticleUnit.PIECE;
        if (switched && stockCheck.hasFractionalStock(article.getId())) {
            throw new BusinessException(FRACTIONAL_STOCK);
        }
    }

    private Article findArticle(UUID articleId) {
        return articleRepository
                .findById(articleId)
                .orElseThrow(() -> new NotFoundException("Article introuvable : " + articleId));
    }

    private static ArticleDetails toDetails(ArticleWDto request) {
        return new ArticleDetails(
                request.name(),
                request.barcode() == null || request.barcode().isBlank()
                        ? null
                        : request.barcode().strip(),
                request.type(),
                request.rangeId(),
                request.unit(),
                request.cost(),
                request.price(),
                request.threshold(),
                request.supplierId());
    }
}
