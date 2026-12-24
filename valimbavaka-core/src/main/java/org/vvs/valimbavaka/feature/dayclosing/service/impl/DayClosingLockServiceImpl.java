package org.vvs.valimbavaka.feature.dayclosing.service.impl;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import org.vvs.valimbavaka.core.exception.BusinessException;
import org.vvs.valimbavaka.feature.day.service.BusinessDayService;
import org.vvs.valimbavaka.feature.dayclosing.domain.ClosedDay;
import org.vvs.valimbavaka.feature.dayclosing.domain.ClosingCountStatus;
import org.vvs.valimbavaka.feature.dayclosing.domain.DayClosingCount;
import org.vvs.valimbavaka.feature.dayclosing.dto.ClosingLineRDto;
import org.vvs.valimbavaka.feature.dayclosing.dto.DayClosingRDto;
import org.vvs.valimbavaka.feature.dayclosing.dto.DayClosingViewRDto;
import org.vvs.valimbavaka.feature.dayclosing.repository.DayClosingCountRepository;
import org.vvs.valimbavaka.feature.dayclosing.service.DayClosingLockService;
import org.vvs.valimbavaka.feature.dayclosing.service.DayClosingService;
import org.vvs.valimbavaka.feature.dayclosing.service.DayClosingViewService;
import org.vvs.valimbavaka.feature.journal.domain.JournalAction;
import org.vvs.valimbavaka.feature.journal.service.JournalService;
import org.vvs.valimbavaka.feature.stock.domain.StockMovementCommand;
import org.vvs.valimbavaka.feature.stock.domain.StockMovementType;

/**
 * Locks today's closing on the saved counts (stock, then cash), corrects the stock with them (JR-08) and closes the
 * business day (JR-06).
 */
@Service
@Transactional(readOnly = true)
public class DayClosingLockServiceImpl implements DayClosingLockService {

    /** Same resource type as the day itself (JR-01, JR-05): the journal of the day shows its closing. */
    static final String RESOURCE_TYPE = "BUSINESS_DAY";

    private static final int LISTED_LIMIT = 10;
    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final BusinessDayService businessDayService;
    private final DayClosingService dayClosingService;
    private final DayClosingViewService viewService;
    private final DayClosingCountRepository countRepository;
    private final ClosingCashFreezer cashFreezer;
    private final ClosingStockCorrector stockCorrector;
    private final ClosingGapRecorder gapRecorder;
    private final JournalService journalService;

    DayClosingLockServiceImpl(
            BusinessDayService businessDayService,
            DayClosingService dayClosingService,
            DayClosingViewService viewService,
            DayClosingCountRepository countRepository,
            ClosingCashFreezer cashFreezer,
            ClosingStockCorrector stockCorrector,
            ClosingGapRecorder gapRecorder,
            JournalService journalService) {
        this.businessDayService = businessDayService;
        this.dayClosingService = dayClosingService;
        this.viewService = viewService;
        this.countRepository = countRepository;
        this.cashFreezer = cashFreezer;
        this.stockCorrector = stockCorrector;
        this.gapRecorder = gapRecorder;
        this.journalService = journalService;
    }

    @Override
    @Transactional
    public DayClosingViewRDto lock(@Nullable LocalDate date) {
        // The day is locked first: a count saved at the same time (JR-05) waits for the end of the closing.
        businessDayService.lockOpenDay(date);
        var closing = dayClosingService.getClosing(date);
        var lines = countedLines(closing);
        var cash = cashFreezer.freeze(closing.businessDayId(), closing.businessDate());
        var corrections = lines.stream()
                .map(line -> line.correction(closing.businessDayId()))
                .toList();
        var corrected = stockCorrector.correct(closing.businessDate(), corrections);
        var day = new ClosedDay(closing.businessDayId(), closing.businessDate());
        gapRecorder.record(day, lines.stream().map(Line::count).toList(), cash);
        businessDayService.closeDay(date);
        journalService.record(
                JournalAction.UPDATE, RESOURCE_TYPE, closing.businessDayId(), description(closing, lines, corrected));
        return viewService.getView(date);
    }

    /**
     * Matches every line of the reconciliation with its saved count. A missing count refuses the lock (422), then a
     * count older than the last movement of its line: the stock would be brought back to a quantity from before that
     * movement (JR-09). Then a gap that was not counted again or has no reason.
     */
    private List<Line> countedLines(DayClosingRDto closing) {
        var saved = savedCounts(closing.businessDayId());
        var lines = new ArrayList<Line>();
        var notCounted = new ArrayList<String>();
        for (var location : closing.locations()) {
            for (var line : location.lines()) {
                var count = saved.get(new LineKey(location.locationId(), line.articleId()));
                if (count == null) {
                    notCounted.add(line.reference());
                } else {
                    lines.add(new Line(count, line));
                }
            }
        }
        refuse("Toutes les lignes doivent être comptées avant le verrouillage : ", notCounted);
        refuse("Le stock a bougé depuis le comptage, recomptez : ", references(lines, ClosingCountStatus.MOVED));
        refuse("Articles à recompter avant le verrouillage : ", references(lines, ClosingCountStatus.RECOUNT));
        refuse("Un motif est obligatoire pour chaque écart : ", references(lines, ClosingCountStatus.UNEXPLAINED));
        return lines;
    }

    private static List<String> references(List<Line> lines, ClosingCountStatus status) {
        return lines.stream()
                .filter(line -> line.count().status(line.line().theoretical()) == status)
                .map(line -> line.line().reference())
                .toList();
    }

    private static void refuse(String message, List<String> references) {
        if (!references.isEmpty()) {
            throw new BusinessException(message + listed(references) + ".");
        }
    }

    private Map<LineKey, DayClosingCount> savedCounts(UUID dayId) {
        var saved = new HashMap<LineKey, DayClosingCount>();
        for (var count : countRepository.findByBusinessDayId(dayId)) {
            saved.put(new LineKey(count.getLocationId(), count.getArticleId()), count);
        }
        return saved;
    }

    /**
     * E.g. {@code Clôture de la journée du 11/11/2026 : 12 ligne(s) comptée(s), 1 écart(s) (ART-0031 -2 Casse), stock
     * corrigé pour 1 ligne(s)}.
     */
    private static String description(DayClosingRDto closing, List<Line> lines, int corrected) {
        var gaps = new ArrayList<String>();
        for (var line : lines) {
            if (line.count().hasGap()) {
                gaps.add(line.gapLabel());
            }
        }
        var text = "Clôture de la journée du %s : %d ligne(s) comptée(s), %d écart(s)"
                .formatted(DATE_FORMAT.format(closing.businessDate()), lines.size(), gaps.size());
        var details = gaps.isEmpty() ? text : text + " (" + listed(gaps) + ")";
        return corrected == 0 ? details : details + ", stock corrigé pour %d ligne(s)".formatted(corrected);
    }

    private static String listed(List<String> items) {
        if (items.size() <= LISTED_LIMIT) {
            return String.join(", ", items);
        }
        var others = items.size() - LISTED_LIMIT;
        return String.join(", ", items.subList(0, LISTED_LIMIT)) + " et " + others + " autre(s)";
    }

    private record LineKey(UUID locationId, UUID articleId) {}

    private record Line(DayClosingCount count, ClosingLineRDto line) {

        /**
         * What brings the stock of the location to the counted quantity; zero without gap. The gap, and not the stock
         * read apart, so that a transfer recorded at this very moment is kept.
         */
        ClosingCorrection correction(UUID dayId) {
            var quantity = count.getCountedQuantity().subtract(line.theoretical());
            var movement = new StockMovementCommand(
                    line.articleId(), count.getLocationId(), StockMovementType.INVENTORY, quantity, dayId);
            return new ClosingCorrection(movement, count.getCountedAt());
        }

        /** E.g. {@code ART-0031 -2 Casse (flacon tombé)}: reference, counted minus theoretical, reason, note. */
        String gapLabel() {
            var gap = count.getCountedQuantity().subtract(count.getTheoreticalQuantity());
            var label = "%s %s %s".formatted(line.reference(), signed(gap), reasonLabel());
            return count.getNote() == null ? label : label + " (" + count.getNote() + ")";
        }

        private String reasonLabel() {
            var reason = count.getReason();
            return reason == null ? "" : reason.label();
        }

        private static String signed(BigDecimal gap) {
            var text = gap.stripTrailingZeros().toPlainString();
            return gap.signum() > 0 ? "+" + text : text;
        }
    }
}
