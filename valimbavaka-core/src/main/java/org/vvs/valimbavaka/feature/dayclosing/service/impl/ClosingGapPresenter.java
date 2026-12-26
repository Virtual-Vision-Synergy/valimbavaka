package org.vvs.valimbavaka.feature.dayclosing.service.impl;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;

import org.vvs.valimbavaka.feature.article.dto.ArticleRDto;
import org.vvs.valimbavaka.feature.article.service.ArticleService;
import org.vvs.valimbavaka.feature.dayclosing.domain.ClosingGap;
import org.vvs.valimbavaka.feature.dayclosing.dto.ClosingGapEntryRDto;
import org.vvs.valimbavaka.feature.dayclosing.dto.ClosingGapHintRDto;
import org.vvs.valimbavaka.feature.dayclosing.repository.ClosingGapRepository;
import org.vvs.valimbavaka.feature.referential.dto.StockLocationRDto;
import org.vvs.valimbavaka.feature.referential.service.ReferentialService;
import org.vvs.valimbavaka.feature.user.service.UserService;

/** Adds the names and the leads to the gaps of a page (JR-09). */
@Component
class ClosingGapPresenter {

    private static final String UNKNOWN = "—";

    private final ClosingGapRepository gapRepository;
    private final ArticleService articleService;
    private final ReferentialService referentialService;
    private final UserService userService;

    ClosingGapPresenter(
            ClosingGapRepository gapRepository,
            ArticleService articleService,
            ReferentialService referentialService,
            UserService userService) {
        this.gapRepository = gapRepository;
        this.articleService = articleService;
        this.referentialService = referentialService;
        this.userService = userService;
    }

    List<ClosingGapEntryRDto> present(List<ClosingGap> gaps) {
        if (gaps.isEmpty()) {
            return List.of();
        }
        var days = gaps.stream().map(ClosingGap::getBusinessDayId).collect(Collectors.toSet());
        // The leads are in the other gaps of the same days, on this page or not
        var related = gapRepository.findByBusinessDayIdIn(days);
        var names = new Names(articles(related), locations(), users(gaps));
        return gaps.stream()
                .map(gap -> toRDto(gap, names, hints(gap, related, names)))
                .toList();
    }

    private static List<ClosingGapHintRDto> hints(ClosingGap gap, List<ClosingGap> related, Names names) {
        var hints = new ArrayList<ClosingGapHintRDto>();
        for (var other : related) {
            if (isSamePlace(gap, other) && gap.units().signum() * other.units().signum() < 0) {
                var type = lead(gap, other);
                if (type != null) {
                    hints.add(new ClosingGapHintRDto(type, names.article(other.getArticleId())));
                }
            }
        }
        return hints;
    }

    private static boolean isSamePlace(ClosingGap gap, ClosingGap other) {
        return gap.getWithdrawalId() == null
                && other.getWithdrawalId() == null
                && !other.getId().equals(gap.getId())
                && other.getBusinessDayId().equals(gap.getBusinessDayId())
                && other.getLocationId().equals(gap.getLocationId());
    }

    /** The two gaps have opposite signs. */
    private static ClosingGapHintRDto.@Nullable Type lead(ClosingGap gap, ClosingGap other) {
        if (gap.getArticleId() != null && other.getArticleId() != null) {
            return gap.units().negate().compareTo(other.units()) == 0 ? ClosingGapHintRDto.Type.SWAPPED : null;
        }
        var cash = gap.getArticleId() == null ? gap : other;
        var explained =
                cash.units().signum() > 0 && gap.getValueAmount().negate().compareTo(other.getValueAmount()) == 0;
        return explained ? ClosingGapHintRDto.Type.FORGOTTEN_SALE : null;
    }

    private static ClosingGapEntryRDto toRDto(ClosingGap gap, Names names, List<ClosingGapHintRDto> hints) {
        var article = names.articles().get(gap.getArticleId());
        var seen = gap.getSeenGap();
        return new ClosingGapEntryRDto(
                gap.getId(),
                gap.getBusinessDate(),
                names.locations().getOrDefault(gap.getLocationId(), UNKNOWN),
                gap.getWithdrawalId() != null,
                gap.getArticleId(),
                article == null ? null : article.code(),
                article == null ? null : article.name(),
                gap.getExpected(),
                gap.getCounted(),
                gap.units(),
                gap.getValueAmount(),
                seen == null || seen.compareTo(gap.units()) == 0 ? null : seen,
                gap.getReason(),
                gap.getNote(),
                names.users().get(gap.getCountedBy()),
                hints,
                gap.getStatus(),
                gap.getFinalReason(),
                gap.getReviewNote(),
                gap.getReviewedAt(),
                names.users().get(gap.getReviewedBy()));
    }

    private Map<UUID, ArticleRDto> articles(List<ClosingGap> gaps) {
        var ids = ids(gaps.stream().map(ClosingGap::getArticleId));
        return ids.isEmpty()
                ? new HashMap<>()
                : new HashMap<>(articleService.getArticlesByIds(ids).stream()
                        .collect(Collectors.toMap(ArticleRDto::id, Function.identity())));
    }

    private Map<UUID, String> locations() {
        return ClosingLocations.active(referentialService).stream()
                .collect(Collectors.toMap(StockLocationRDto::id, StockLocationRDto::label));
    }

    /** A page names a handful of users. */
    private Map<UUID, String> users(List<ClosingGap> gaps) {
        var names = new HashMap<UUID, String>();
        var authors = gaps.stream().flatMap(gap -> Stream.of(gap.getCountedBy(), gap.getReviewedBy()));
        for (var id : ids(authors)) {
            var user = userService.getUserById(id);
            names.put(id, "%s %s".formatted(user.firstName(), user.lastName()));
        }
        return names;
    }

    private static Collection<UUID> ids(Stream<@Nullable UUID> values) {
        return values.filter(Objects::nonNull).collect(Collectors.toSet());
    }

    /** HashMaps: a gap without article or author is looked up with {@code null}. */
    private record Names(Map<UUID, ArticleRDto> articles, Map<UUID, String> locations, Map<UUID, String> users) {

        @Nullable
        String article(@Nullable UUID id) {
            var article = articles.get(id);
            return article == null ? null : article.name();
        }
    }
}
