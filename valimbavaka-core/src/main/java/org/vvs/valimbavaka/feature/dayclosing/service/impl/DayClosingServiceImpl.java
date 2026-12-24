package org.vvs.valimbavaka.feature.dayclosing.service.impl;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import org.vvs.valimbavaka.core.exception.ConflictException;
import org.vvs.valimbavaka.feature.article.dto.ArticleRDto;
import org.vvs.valimbavaka.feature.article.service.ArticleService;
import org.vvs.valimbavaka.feature.day.dto.BusinessDayRDto;
import org.vvs.valimbavaka.feature.day.service.BusinessDayService;
import org.vvs.valimbavaka.feature.dayclosing.domain.DayClosingCount;
import org.vvs.valimbavaka.feature.dayclosing.dto.ClosingGapRDto;
import org.vvs.valimbavaka.feature.dayclosing.dto.ClosingLineRDto;
import org.vvs.valimbavaka.feature.dayclosing.dto.ClosingLocationRDto;
import org.vvs.valimbavaka.feature.dayclosing.dto.DayClosingRDto;
import org.vvs.valimbavaka.feature.dayclosing.repository.DayClosingCountRepository;
import org.vvs.valimbavaka.feature.dayclosing.service.DayClosingService;
import org.vvs.valimbavaka.feature.referential.dto.StockLocationRDto;
import org.vvs.valimbavaka.feature.referential.service.ReferentialService;
import org.vvs.valimbavaka.feature.stock.dto.StockMovementTotalRDto;
import org.vvs.valimbavaka.feature.stock.service.StockDayLedgerService;

/**
 * Reconciles the three points of sale (store, delivery, salon) from the stock movements of the day. The warehouse
 * is not reconciled: it is the source of the morning transfers.
 */
@Service
@Transactional(readOnly = true)
public class DayClosingServiceImpl implements DayClosingService {

    static final ZoneId BUSINESS_ZONE = ZoneId.of("Indian/Antananarivo");

    static final String DELIVERY_CODE = "DELIVERY";

    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final BusinessDayService businessDayService;
    private final ReferentialService referentialService;
    private final StockDayLedgerService stockDayLedgerService;
    private final ArticleService articleService;
    private final DayClosingCountRepository countRepository;
    private final Clock clock;

    DayClosingServiceImpl(
            BusinessDayService businessDayService,
            ReferentialService referentialService,
            StockDayLedgerService stockDayLedgerService,
            ArticleService articleService,
            DayClosingCountRepository countRepository,
            Clock clock) {
        this.businessDayService = businessDayService;
        this.referentialService = referentialService;
        this.stockDayLedgerService = stockDayLedgerService;
        this.articleService = articleService;
        this.countRepository = countRepository;
        this.clock = clock;
    }

    @Override
    public DayClosingRDto getClosing(@Nullable LocalDate date) {
        var day = businessDayService.findDay(date);
        if (day == null) {
            var missing = date == null ? LocalDate.now(clock.withZone(BUSINESS_ZONE)) : date;
            throw new ConflictException("La journée du %s n'est pas ouverte.".formatted(DATE_FORMAT.format(missing)));
        }
        var locations = ClosingLocations.active(referentialService);
        var tallies = tallies(day.businessDate(), locations);
        tallies.removeCorrections(corrections(day));
        var articles = articleService.getArticlesByIds(tallies.articleIds()).stream()
                .collect(Collectors.toMap(ArticleRDto::id, Function.identity()));
        var counts = countsOf(day.id());
        var blocks = locations.stream()
                .map(location -> block(location, tallies.of(location.id()), articles, counts))
                .toList();
        return new DayClosingRDto(day.id(), day.businessDate(), day.status(), blocks);
    }

    @Override
    public List<ClosingGapRDto> getFrozenGaps(UUID businessDayId) {
        return countRepository.findByBusinessDayId(businessDayId).stream()
                .filter(DayClosingCount::hasGap)
                .map(count -> new ClosingGapRDto(
                        count.getArticleId(), count.getCountedQuantity().subtract(count.getTheoreticalQuantity())))
                .toList();
    }

    /** Stock corrected by the lock of the day, when it was locked that same day: a late one belongs to the next day. */
    private List<StockMovementTotalRDto> corrections(BusinessDayRDto day) {
        var from = day.businessDate().atStartOfDay(BUSINESS_ZONE).toInstant();
        var to = day.businessDate().plusDays(1).atStartOfDay(BUSINESS_ZONE).toInstant();
        return stockDayLedgerService.getMovementTotalsOf(day.id(), from, to);
    }

    /** The day runs from midnight to midnight in Madagascar (the same day as the sales, JR-03). */
    private ClosingTallies tallies(LocalDate date, List<StockLocationRDto> locations) {
        var from = date.atStartOfDay(BUSINESS_ZONE).toInstant();
        var to = endOfReading(date);
        var ids = locations.stream().map(StockLocationRDto::id).toList();
        var deliveryIds = locations.stream()
                .filter(location -> DELIVERY_CODE.equals(location.code()))
                .map(StockLocationRDto::id)
                .collect(Collectors.toUnmodifiableSet());
        var tallies = new ClosingTallies(deliveryIds);
        tallies.addOpening(stockDayLedgerService.getBalancesBefore(from, ids));
        tallies.addMovements(stockDayLedgerService.getMovementTotals(from, to, ids));
        tallies.addSystemStock(stockDayLedgerService.getBalancesBefore(to, ids));
        return tallies;
    }

    /** What moves after the lock belongs to the next day (JR-10): a closed day is read as it was when it was locked. */
    private Instant endOfReading(LocalDate date) {
        var midnight = date.plusDays(1).atStartOfDay(BUSINESS_ZONE).toInstant();
        var closure = businessDayService.findClosure(date);
        return closure == null || midnight.isBefore(closure.closedAt()) ? midnight : closure.closedAt();
    }

    /** Counts saved for the day (JR-05), by location then article. */
    private Map<UUID, Map<UUID, DayClosingCount>> countsOf(UUID dayId) {
        var counts = new HashMap<UUID, Map<UUID, DayClosingCount>>();
        for (var count : countRepository.findByBusinessDayId(dayId)) {
            counts.computeIfAbsent(count.getLocationId(), id -> new HashMap<>()).put(count.getArticleId(), count);
        }
        return counts;
    }

    private static ClosingLocationRDto block(
            StockLocationRDto location,
            Map<UUID, ClosingTally> tallies,
            Map<UUID, ArticleRDto> articles,
            Map<UUID, Map<UUID, DayClosingCount>> counts) {
        var saved = counts.getOrDefault(location.id(), Map.of());
        var lines = tallies.entrySet().stream()
                .filter(entry -> !entry.getValue().isEmpty() && articles.containsKey(entry.getKey()))
                .map(entry -> line(articles.get(entry.getKey()), entry.getValue(), saved.get(entry.getKey())))
                .sorted(Comparator.comparing(ClosingLineRDto::name, String.CASE_INSENSITIVE_ORDER)
                        .thenComparing(ClosingLineRDto::reference))
                .toList();
        return new ClosingLocationRDto(location.id(), location.code(), location.label(), lines);
    }

    private static ClosingLineRDto line(ArticleRDto article, ClosingTally tally, @Nullable DayClosingCount count) {
        return new ClosingLineRDto(
                article.id(),
                article.code(),
                article.name(),
                tally.opening(),
                tally.received(),
                tally.transferred(),
                tally.returned(),
                tally.sold(),
                tally.delivered(),
                tally.salon(),
                tally.shooting(),
                tally.theoretical(),
                tally.systemStock(),
                tally.gap(),
                count == null ? null : count.getCountedQuantity(),
                count == null ? null : count.getReason());
    }
}
