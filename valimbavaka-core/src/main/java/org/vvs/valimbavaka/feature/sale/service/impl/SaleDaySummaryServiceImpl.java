package org.vvs.valimbavaka.feature.sale.service.impl;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import org.vvs.valimbavaka.feature.article.dto.ArticleRDto;
import org.vvs.valimbavaka.feature.article.service.ArticleService;
import org.vvs.valimbavaka.feature.sale.domain.SaleFilter;
import org.vvs.valimbavaka.feature.sale.dto.SaleDaySellerRDto;
import org.vvs.valimbavaka.feature.sale.dto.SaleDaySummaryRDto;
import org.vvs.valimbavaka.feature.sale.dto.SoldArticleRDto;
import org.vvs.valimbavaka.feature.sale.repository.SaleQueryRepository;
import org.vvs.valimbavaka.feature.sale.repository.SoldArticleTotal;
import org.vvs.valimbavaka.feature.sale.service.SaleDaySummaryService;
import org.vvs.valimbavaka.feature.user.service.UserService;

@Service
@Transactional(readOnly = true)
public class SaleDaySummaryServiceImpl implements SaleDaySummaryService {

    private final SaleQueryRepository saleQueryRepository;
    private final ArticleService articleService;
    private final UserService userService;
    private final Clock clock;

    SaleDaySummaryServiceImpl(
            SaleQueryRepository saleQueryRepository,
            ArticleService articleService,
            UserService userService,
            Clock clock) {
        this.saleQueryRepository = saleQueryRepository;
        this.articleService = articleService;
        this.userService = userService;
        this.clock = clock;
    }

    @Override
    public SaleDaySummaryRDto getSummary(SaleFilter filter) {
        var requested = filter.businessDate();
        var day = requested != null ? requested : LocalDate.now(clock.withZone(SaleQueryServiceImpl.BUSINESS_ZONE));
        var totals = saleQueryRepository.soldArticles(day, filter.salesChannelId(), filter.sellerId());
        var returns = saleQueryRepository.returnedArticles(day, filter.salesChannelId(), filter.sellerId());
        var articles = articles(totals, returns);
        var amount = sum(totals, SoldArticleTotal::amount);
        var returnedAmount = sum(returns, SoldArticleTotal::amount);
        return new SaleDaySummaryRDto(
                day,
                sum(totals, SoldArticleTotal::quantity),
                amount,
                rows(totals, articles),
                sum(returns, SoldArticleTotal::quantity),
                returnedAmount,
                rows(returns, articles),
                amount.subtract(returnedAmount),
                sellers(day));
    }

    private Map<UUID, ArticleRDto> articles(List<SoldArticleTotal> totals, List<SoldArticleTotal> returns) {
        var ids = Stream.concat(totals.stream(), returns.stream())
                .map(SoldArticleTotal::articleId)
                .collect(Collectors.toSet());
        return articleService.getArticlesByIds(ids).stream()
                .collect(Collectors.toMap(ArticleRDto::id, Function.identity()));
    }

    private static List<SoldArticleRDto> rows(List<SoldArticleTotal> totals, Map<UUID, ArticleRDto> articles) {
        return totals.stream()
                .map(total -> toRDto(total, articles.get(total.articleId())))
                .sorted(Comparator.comparing(SoldArticleRDto::quantity)
                        .reversed()
                        .thenComparing(
                                SoldArticleRDto::articleName, Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER)))
                .toList();
    }

    private static SoldArticleRDto toRDto(SoldArticleTotal total, @Nullable ArticleRDto article) {
        return new SoldArticleRDto(
                total.articleId(),
                article == null ? null : article.code(),
                article == null ? null : article.name(),
                total.quantity(),
                total.amount());
    }

    /** A handful of sellers a day: one read each, as for the names of the sales list. */
    private List<SaleDaySellerRDto> sellers(LocalDate day) {
        return saleQueryRepository.sellerIds(day).stream()
                .map(userService::getUserById)
                .map(user -> new SaleDaySellerRDto(user.id(), "%s %s".formatted(user.firstName(), user.lastName())))
                .sorted(Comparator.comparing(SaleDaySellerRDto::name, String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    private static BigDecimal sum(List<SoldArticleTotal> totals, Function<SoldArticleTotal, BigDecimal> value) {
        return totals.stream().map(value).reduce(BigDecimal.ZERO, BigDecimal::add);
    }
}
