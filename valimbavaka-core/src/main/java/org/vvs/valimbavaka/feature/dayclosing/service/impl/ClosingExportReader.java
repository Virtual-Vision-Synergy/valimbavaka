package org.vvs.valimbavaka.feature.dayclosing.service.impl;

import java.time.Clock;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;

import org.vvs.valimbavaka.core.exception.ConflictException;
import org.vvs.valimbavaka.feature.article.dto.ArticleRDto;
import org.vvs.valimbavaka.feature.article.service.ArticleService;
import org.vvs.valimbavaka.feature.day.service.BusinessDayService;
import org.vvs.valimbavaka.feature.dayclosing.domain.ClosingGapReason;
import org.vvs.valimbavaka.feature.dayclosing.domain.DayClosingCount;
import org.vvs.valimbavaka.feature.dayclosing.dto.ClosingCashLineRDto;
import org.vvs.valimbavaka.feature.dayclosing.dto.ClosingCashRDto;
import org.vvs.valimbavaka.feature.dayclosing.dto.ClosingStockRowRDto;
import org.vvs.valimbavaka.feature.dayclosing.repository.DayClosingCountRepository;
import org.vvs.valimbavaka.feature.dayclosing.service.DayClosingCashService;
import org.vvs.valimbavaka.feature.sale.domain.SaleFilter;
import org.vvs.valimbavaka.feature.sale.service.SaleDaySummaryService;
import org.vvs.valimbavaka.feature.user.service.UserService;

/** Reads what the lock froze for a day (JR-06), with the names to print, and the articles sold that day. */
@Component
class ClosingExportReader {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final String UNKNOWN = "—";
    private static final Map<ClosingGapReason, String> REASONS = Map.of(
            ClosingGapReason.BREAKAGE, "Casse",
            ClosingGapReason.LOSS, "Perte",
            ClosingGapReason.ENTRY_ERROR, "Erreur de saisie",
            ClosingGapReason.SAMPLE, "Échantillon",
            ClosingGapReason.OTHER, "Autre");

    private final BusinessDayService businessDayService;
    private final DayClosingCashService cashService;
    private final DayClosingCountRepository countRepository;
    private final ArticleService articleService;
    private final SaleDaySummaryService saleDaySummaryService;
    private final UserService userService;
    private final Clock clock;

    ClosingExportReader(
            BusinessDayService businessDayService,
            DayClosingCashService cashService,
            DayClosingCountRepository countRepository,
            ArticleService articleService,
            SaleDaySummaryService saleDaySummaryService,
            UserService userService,
            Clock clock) {
        this.businessDayService = businessDayService;
        this.cashService = cashService;
        this.countRepository = countRepository;
        this.articleService = articleService;
        this.saleDaySummaryService = saleDaySummaryService;
        this.userService = userService;
        this.clock = clock;
    }

    ClosingExportData read(@Nullable LocalDate requested) {
        var date = requested != null ? requested : LocalDate.now(clock.withZone(DayClosingServiceImpl.BUSINESS_ZONE));
        var closure = businessDayService.findClosure(date);
        if (closure == null) {
            throw new ConflictException("La journée du %s n'est pas clôturée.".formatted(DATE.format(date)));
        }
        var cash = cashService.getCash(date);
        return new ClosingExportData(
                date,
                closure.closedAt(),
                nameOf(closure.closedBy()),
                cash,
                stock(date, cash),
                saleDaySummaryService.getSummary(new SaleFilter(date, null, null)));
    }

    /** Lines of the count, location by location in the order of the closing, then by article name. */
    private List<ClosingStockRowRDto> stock(LocalDate date, ClosingCashRDto cash) {
        var day = businessDayService.findDay(date);
        var counts = day == null ? List.<DayClosingCount>of() : countRepository.findByBusinessDayId(day.id());
        var articles = articleService
                .getArticlesByIds(
                        counts.stream().map(DayClosingCount::getArticleId).collect(Collectors.toSet()))
                .stream()
                .collect(Collectors.toMap(ArticleRDto::id, Function.identity()));
        return cash.locations().stream()
                .flatMap(location -> counts.stream()
                        .filter(count -> count.getLocationId().equals(location.locationId()))
                        .map(count -> row(location, count, articles.get(count.getArticleId())))
                        .sorted(Comparator.comparing(ClosingStockRowRDto::article, String.CASE_INSENSITIVE_ORDER)))
                .toList();
    }

    private static ClosingStockRowRDto row(
            ClosingCashLineRDto location, DayClosingCount count, @Nullable ArticleRDto article) {
        var reason = count.getReason();
        return new ClosingStockRowRDto(
                location.label(),
                article == null ? UNKNOWN : article.name(),
                article == null ? UNKNOWN : article.code(),
                count.getTheoreticalQuantity(),
                count.getCountedQuantity(),
                count.getCountedQuantity().subtract(count.getTheoreticalQuantity()),
                reason == null ? null : REASONS.get(reason));
    }

    private String nameOf(@Nullable UUID userId) {
        if (userId == null) {
            return UNKNOWN;
        }
        var user = userService.getUserById(userId);
        return "%s %s".formatted(user.firstName(), user.lastName());
    }
}
