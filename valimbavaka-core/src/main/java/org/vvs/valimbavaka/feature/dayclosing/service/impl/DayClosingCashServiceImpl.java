package org.vvs.valimbavaka.feature.dayclosing.service.impl;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import org.vvs.valimbavaka.core.exception.BusinessException;
import org.vvs.valimbavaka.core.exception.ConflictException;
import org.vvs.valimbavaka.core.exception.NotFoundException;
import org.vvs.valimbavaka.feature.day.domain.DayStatus;
import org.vvs.valimbavaka.feature.day.dto.BusinessDayRDto;
import org.vvs.valimbavaka.feature.day.service.BusinessDayService;
import org.vvs.valimbavaka.feature.dayclosing.domain.CashCount;
import org.vvs.valimbavaka.feature.dayclosing.domain.CashTotals;
import org.vvs.valimbavaka.feature.dayclosing.domain.ClosingCountStatus;
import org.vvs.valimbavaka.feature.dayclosing.domain.DayClosingCash;
import org.vvs.valimbavaka.feature.dayclosing.dto.ClosingCashCountWDto;
import org.vvs.valimbavaka.feature.dayclosing.dto.ClosingCashLineRDto;
import org.vvs.valimbavaka.feature.dayclosing.dto.ClosingCashRDto;
import org.vvs.valimbavaka.feature.dayclosing.dto.ClosingCashWDto;
import org.vvs.valimbavaka.feature.dayclosing.repository.DayClosingCashRepository;
import org.vvs.valimbavaka.feature.dayclosing.service.DayClosingCashService;
import org.vvs.valimbavaka.feature.journal.domain.JournalAction;
import org.vvs.valimbavaka.feature.journal.service.JournalService;
import org.vvs.valimbavaka.feature.referential.dto.StockLocationRDto;
import org.vvs.valimbavaka.feature.referential.service.ReferentialService;
import org.vvs.valimbavaka.feature.salonservice.dto.ServiceRecordRDto;
import org.vvs.valimbavaka.feature.salonservice.service.ServiceRecordService;

/** Reads and saves the evening cash of today (JR-06); the lock freezes it through {@link ClosingCashFreezer}. */
@Service
@Transactional(readOnly = true)
public class DayClosingCashServiceImpl implements DayClosingCashService {

    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final BusinessDayService businessDayService;
    private final ReferentialService referentialService;
    private final ServiceRecordService serviceRecordService;
    private final ClosingCashReader reader;
    private final DayClosingCashRepository cashRepository;
    private final JournalService journalService;
    private final ClosingAuthor closingAuthor;
    private final Clock clock;

    DayClosingCashServiceImpl(
            BusinessDayService businessDayService,
            ReferentialService referentialService,
            ServiceRecordService serviceRecordService,
            ClosingCashReader reader,
            DayClosingCashRepository cashRepository,
            JournalService journalService,
            ClosingAuthor closingAuthor,
            Clock clock) {
        this.businessDayService = businessDayService;
        this.referentialService = referentialService;
        this.serviceRecordService = serviceRecordService;
        this.reader = reader;
        this.cashRepository = cashRepository;
        this.journalService = journalService;
        this.closingAuthor = closingAuthor;
        this.clock = clock;
    }

    @Override
    public ClosingCashRDto getCash(@Nullable LocalDate date) {
        var day = businessDayService.findDay(date);
        if (day == null) {
            var missing = date == null ? LocalDate.now(clock.withZone(DayClosingServiceImpl.BUSINESS_ZONE)) : date;
            throw new ConflictException("La journée du %s n'est pas ouverte.".formatted(DATE_FORMAT.format(missing)));
        }
        return read(day);
    }

    @Override
    @Transactional
    public ClosingCashRDto saveCash(@Nullable LocalDate date, ClosingCashWDto request) {
        // The day is locked first: a closing running at the same time finishes before this count is saved.
        var day = businessDayService.lockOpenDay(date);
        var changed = persist(day, resolve(request.counts()));
        if (!changed.isEmpty()) {
            var text = "Comptage de caisse du %s : %s";
            journalService.record(
                    JournalAction.UPDATE,
                    DayClosingCountServiceImpl.RESOURCE_TYPE,
                    day.id(),
                    text.formatted(DATE_FORMAT.format(day.businessDate()), String.join(", ", changed)));
        }
        return read(day);
    }

    /** Each location once (404 if not part of the closing, 422 if sent twice or leaving more than it counted). */
    private Map<StockLocationRDto, ClosingCashCountWDto> resolve(List<ClosingCashCountWDto> counts) {
        var locations = ClosingLocations.active(referentialService);
        var amounts = new LinkedHashMap<StockLocationRDto, ClosingCashCountWDto>();
        for (var count : counts) {
            var location = locations.stream()
                    .filter(item -> item.id().equals(count.locationId()))
                    .findFirst()
                    .orElseThrow(() -> new NotFoundException(
                            "L'emplacement %s n'a pas de caisse dans la clôture.".formatted(count.locationId())));
            if (count.floatLeft() != null && count.floatLeft().compareTo(count.counted()) > 0) {
                throw new BusinessException(
                        "Le fond laissé dépasse le montant compté : %s.".formatted(location.label()));
            }
            if (amounts.put(location, count) != null) {
                var message = "La caisse d'un emplacement ne peut être comptée qu'une fois : %s.";
                throw new BusinessException(message.formatted(location.label()));
            }
        }
        return amounts;
    }

    /** Creates or replaces the counts; returns the ones that changed, as written in the journal. */
    private List<String> persist(BusinessDayRDto day, Map<StockLocationRDto, ClosingCashCountWDto> amounts) {
        var totals = reader.totals(day.businessDate());
        var saved = reader.saved(day.id());
        var author = closingAuthor.current();
        var now = clock.instant();
        var lines = new ArrayList<DayClosingCash>();
        var changed = new ArrayList<String>();
        for (var entry : amounts.entrySet()) {
            var location = entry.getKey();
            var expected = totals.getOrDefault(location.id(), CashTotals.NONE);
            var line = saved.getOrDefault(location.id(), DayClosingCash.create(day.id(), location.id(), expected));
            var count = entry.getValue();
            var counted = new CashCount(count.counted(), count.floatLeft(), count.cleanNote(), now, author);
            if (line.count(counted, expected)) {
                lines.add(line);
                changed.add("%s %s Ar%s"
                        .formatted(
                                location.label(),
                                ClosingCashFreezer.plain(count.counted()),
                                ClosingCashFreezer.floatLeft(line)));
            }
        }
        cashRepository.saveAll(lines);
        return changed;
    }

    /** An open day is computed from the sales and expenses, a closed one reads what the lock froze. */
    private ClosingCashRDto read(BusinessDayRDto day) {
        var saved = reader.saved(day.id());
        var totals = day.status() == DayStatus.CLOSED ? null : reader.totals(day.businessDate());
        var blind = totals != null && closingAuthor.current().blind();
        var lines = new ArrayList<ClosingCashLineRDto>();
        for (var location : ClosingLocations.active(referentialService)) {
            var line = saved.get(location.id());
            var amounts = totals == null ? frozen(line) : totals.getOrDefault(location.id(), CashTotals.NONE);
            var view = toRDto(location, line, amounts);
            lines.add(blind ? hidden(view) : view);
        }
        var services = servicesOf(day.businessDate());
        var servicesTotal = services.stream().map(ServiceRecordRDto::price).reduce(BigDecimal.ZERO, BigDecimal::add);
        var net = reader.net(day.businessDate());
        // The total of the sales would give the expected cash away
        var hidden = blind && lines.stream().anyMatch(line -> line.required() && line.expected() == null);
        return new ClosingCashRDto(
                day.businessDate(),
                day.status(),
                lines,
                services.size(),
                servicesTotal,
                hidden ? null : net.sales(),
                net.expenses(),
                hidden ? null : net.net());
    }

    /** Amounts frozen by the lock; {@code null} for a day closed before the cash was recorded. */
    private static @Nullable CashTotals frozen(@Nullable DayClosingCash line) {
        return line == null ? null : line.totals();
    }

    private static ClosingCashLineRDto toRDto(
            StockLocationRDto location, @Nullable DayClosingCash saved, @Nullable CashTotals totals) {
        var expected = totals == null ? null : totals.expected();
        var counted = saved == null ? null : saved.getCountedAmount();
        return new ClosingCashLineRDto(
                location.id(),
                location.code(),
                location.label(),
                expected,
                totals == null ? null : totals.otherMethods(),
                totals == null ? null : totals.expenses(),
                totals == null ? null : totals.openingFloat(),
                counted,
                saved == null ? null : saved.getFloatLeftAmount(),
                counted == null || expected == null ? null : counted.subtract(expected),
                saved == null ? null : saved.getCountedAt(),
                saved == null || totals == null ? ClosingCountStatus.NOT_COUNTED : saved.status(totals),
                expected != null && expected.signum() != 0,
                saved == null ? null : saved.getNote(),
                saved == null ? null : saved.getSeenGap());
    }

    /** What a user who counts blind may see (JR-09). */
    private static ClosingCashLineRDto hidden(ClosingCashLineRDto line) {
        var shown = line.status().revealsExpected();
        return new ClosingCashLineRDto(
                line.locationId(),
                line.code(),
                line.label(),
                shown ? line.expected() : null,
                line.otherMethods(),
                line.cashExpenses(),
                line.openingFloat(),
                line.counted(),
                line.floatLeft(),
                shown ? line.gap() : null,
                line.countedAt(),
                line.status(),
                line.required(),
                line.note(),
                null);
    }

    private List<ServiceRecordRDto> servicesOf(LocalDate date) {
        var zone = DayClosingServiceImpl.BUSINESS_ZONE;
        return serviceRecordService.getServiceRecordsBetween(
                date.atStartOfDay(zone).toInstant(),
                date.plusDays(1).atStartOfDay(zone).toInstant());
    }
}
