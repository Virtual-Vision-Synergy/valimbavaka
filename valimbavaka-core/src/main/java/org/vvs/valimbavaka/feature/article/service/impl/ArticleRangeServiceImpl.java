package org.vvs.valimbavaka.feature.article.service.impl;

import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import org.vvs.valimbavaka.core.exception.BusinessException;
import org.vvs.valimbavaka.core.exception.NotFoundException;
import org.vvs.valimbavaka.feature.article.domain.Article;
import org.vvs.valimbavaka.feature.article.domain.ArticleType;
import org.vvs.valimbavaka.feature.article.dto.ArticleRangeChangeRDto;
import org.vvs.valimbavaka.feature.article.dto.ArticleRangeChangeWDto;
import org.vvs.valimbavaka.feature.article.dto.ArticleRangeCountRDto;
import org.vvs.valimbavaka.feature.article.dto.SellableArticleCountRDto;
import org.vvs.valimbavaka.feature.article.repository.ArticleRangeCount;
import org.vvs.valimbavaka.feature.article.repository.ArticleRepository;
import org.vvs.valimbavaka.feature.article.service.ArticleRangeService;
import org.vvs.valimbavaka.feature.journal.domain.JournalAction;
import org.vvs.valimbavaka.feature.journal.service.JournalService;
import org.vvs.valimbavaka.feature.referential.service.ReferentialService;

@Service
@Transactional(readOnly = true)
public class ArticleRangeServiceImpl implements ArticleRangeService {

    private static final String RESOURCE_TYPE = "ARTICLE";

    private final ArticleRepository articleRepository;
    private final ReferentialService referentialService;
    private final JournalService journalService;

    ArticleRangeServiceImpl(
            ArticleRepository articleRepository, ReferentialService referentialService, JournalService journalService) {
        this.articleRepository = articleRepository;
        this.referentialService = referentialService;
        this.journalService = journalService;
    }

    @Override
    @Transactional
    public ArticleRangeChangeRDto changeRange(ArticleRangeChangeWDto request) {
        if (!referentialService.isActiveProductRange(request.rangeId())) {
            throw new BusinessException("Gamme introuvable ou désactivée : " + request.rangeId());
        }
        var articles = finishedProducts(Set.copyOf(request.articleIds()));
        var updated = 0;
        for (var article : articles) {
            if (article.changeRange(request.rangeId())) {
                updated++;
                var description = "Changement de gamme de l'article " + article.label();
                journalService.record(JournalAction.UPDATE, RESOURCE_TYPE, article.getId(), description);
            }
        }
        return new ArticleRangeChangeRDto(updated, articles.size() - updated);
    }

    /** The whole selection is checked before the first change. */
    private List<Article> finishedProducts(Set<UUID> articleIds) {
        var articles = articleRepository.findByIdIn(articleIds);
        if (articles.size() < articleIds.size()) {
            var known = articles.stream().map(Article::getId).collect(Collectors.toSet());
            var missing = articleIds.stream().filter(id -> !known.contains(id)).findFirst();
            throw new NotFoundException("Article introuvable : " + missing.orElseThrow());
        }
        var refused = articles.stream()
                .filter(article -> article.getType() != ArticleType.FINISHED)
                .map(Article::label)
                .sorted()
                .collect(Collectors.joining(", "));
        if (!refused.isEmpty()) {
            throw new BusinessException("Seul un produit fini a une gamme. Retirez de la sélection : " + refused);
        }
        return articles;
    }

    @Override
    public SellableArticleCountRDto getSellableCounts() {
        var counts = articleRepository.countActiveByRange(ArticleType.FINISHED);
        var total = counts.stream().mapToLong(ArticleRangeCount::count).sum();
        return new SellableArticleCountRDto(
                total,
                counts.stream()
                        .flatMap(count -> Stream.ofNullable(count.rangeId())
                                .map(rangeId -> new ArticleRangeCountRDto(rangeId, count.count())))
                        .toList());
    }
}
