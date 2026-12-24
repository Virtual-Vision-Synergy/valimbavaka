package org.vvs.valimbavaka.feature.dayclosing.service.impl;

import java.math.BigDecimal;
import java.time.Clock;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.stream.Collectors;

import org.springframework.stereotype.Component;

import org.vvs.valimbavaka.feature.article.dto.ArticleRDto;
import org.vvs.valimbavaka.feature.article.service.ArticleService;
import org.vvs.valimbavaka.feature.dayclosing.domain.ClosedDay;
import org.vvs.valimbavaka.feature.dayclosing.domain.ClosingGap;
import org.vvs.valimbavaka.feature.dayclosing.domain.ClosingGapReview;
import org.vvs.valimbavaka.feature.dayclosing.domain.CountAuthor;
import org.vvs.valimbavaka.feature.dayclosing.domain.DayClosingCash;
import org.vvs.valimbavaka.feature.dayclosing.domain.DayClosingCount;
import org.vvs.valimbavaka.feature.dayclosing.repository.ClosingGapRepository;

/**
 * Keeps the gaps of a day at its lock, in its transaction (JR-09). They wait for the administrator, except those that
 * the administrator counted and locks: there is nobody else to ask.
 */
@Component
class ClosingGapRecorder {

    private final ClosingGapRepository gapRepository;
    private final ArticleService articleService;
    private final ClosingAuthor closingAuthor;
    private final Clock clock;

    ClosingGapRecorder(
            ClosingGapRepository gapRepository,
            ArticleService articleService,
            ClosingAuthor closingAuthor,
            Clock clock) {
        this.gapRepository = gapRepository;
        this.articleService = articleService;
        this.closingAuthor = closingAuthor;
        this.clock = clock;
    }

    /** Gaps of the counts and of the cash, and those a user saw before counting again. */
    void record(ClosedDay day, List<DayClosingCount> counts, List<DayClosingCash> cash) {
        var kept = counts.stream()
                .filter(count -> count.hasGap() || count.getSeenGap() != null)
                .toList();
        var prices = prices(kept.stream().map(DayClosingCount::getArticleId).collect(Collectors.toSet()));
        var gaps = new ArrayList<ClosingGap>();
        for (var count : kept) {
            gaps.add(ClosingGap.ofArticle(day, count, prices.getOrDefault(count.getArticleId(), BigDecimal.ZERO)));
        }
        for (var line : cash) {
            if (line.hasGap() || line.getSeenGap() != null) {
                gaps.add(ClosingGap.ofCash(day, line));
            }
        }
        var author = closingAuthor.current();
        gaps.stream()
                .filter(gap -> isOwn(gap, author))
                .forEach(gap -> gap.review(
                        new ClosingGapReview(gap.getReason(), gap.getNote(), clock.instant(), author.userId())));
        gapRepository.saveAll(gaps);
    }

    private static boolean isOwn(ClosingGap gap, CountAuthor author) {
        return !author.blind() && (gap.getCountedBy() == null || Objects.equals(gap.getCountedBy(), author.userId()));
    }

    /** An article without price is absent. */
    private Map<UUID, BigDecimal> prices(Collection<UUID> articleIds) {
        if (articleIds.isEmpty()) {
            return Map.of();
        }
        return articleService.getArticlesByIds(articleIds).stream()
                .filter(article -> article.price() != null)
                .collect(Collectors.toMap(ArticleRDto::id, article -> Objects.requireNonNull(article.price())));
    }
}
