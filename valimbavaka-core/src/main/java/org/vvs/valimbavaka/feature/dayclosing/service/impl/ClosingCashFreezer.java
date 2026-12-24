package org.vvs.valimbavaka.feature.dayclosing.service.impl;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

import org.springframework.stereotype.Component;

import org.vvs.valimbavaka.feature.dayclosing.domain.CashTotals;
import org.vvs.valimbavaka.feature.dayclosing.domain.DayClosingCash;
import org.vvs.valimbavaka.feature.dayclosing.repository.DayClosingCashRepository;
import org.vvs.valimbavaka.feature.journal.domain.JournalAction;
import org.vvs.valimbavaka.feature.journal.service.JournalService;
import org.vvs.valimbavaka.feature.referential.service.ReferentialService;

/**
 * Cash side of the lock (JR-06), in its transaction: every location that expects cash must be counted, then the
 * expected amounts are frozen and the gaps traced in the journal.
 */
@Component
class ClosingCashFreezer {

    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final ReferentialService referentialService;
    private final ClosingCashReader reader;
    private final DayClosingCashRepository cashRepository;
    private final ClosingAuthor closingAuthor;
    private final JournalService journalService;

    ClosingCashFreezer(
            ReferentialService referentialService,
            ClosingCashReader reader,
            DayClosingCashRepository cashRepository,
            ClosingAuthor closingAuthor,
            JournalService journalService) {
        this.referentialService = referentialService;
        this.reader = reader;
        this.cashRepository = cashRepository;
        this.closingAuthor = closingAuthor;
        this.journalService = journalService;
    }

    /**
     * Freezes and returns the cash of every location. 422 naming the locations that still need a count: never counted
     * though cash is expected, changed since the count, or with a gap that a user who counts blind has not explained.
     */
    List<DayClosingCash> freeze(UUID dayId, LocalDate date) {
        var totals = reader.totals(date);
        var saved = reader.saved(dayId);
        var lines = new ArrayList<DayClosingCash>();
        var problems = new CashProblems(closingAuthor.current().blind());
        var counted = new ArrayList<String>();
        for (var location : ClosingLocations.active(referentialService)) {
            var expected = totals.getOrDefault(location.id(), CashTotals.NONE);
            var line = saved.getOrDefault(location.id(), DayClosingCash.create(dayId, location.id(), expected));
            problems.check(location.label(), line.status(expected), expected);
            line.freeze(expected);
            lines.add(line);
            if (line.getCountedAmount() != null) {
                counted.add(description(location.label(), expected, line));
            }
        }
        problems.refuse();
        cashRepository.saveAll(lines);
        trace(dayId, date, counted);
        return lines;
    }

    private void trace(UUID dayId, LocalDate date, List<String> counted) {
        if (!counted.isEmpty()) {
            var text = "Caisse de la journée du %s : %s";
            journalService.record(
                    JournalAction.UPDATE,
                    DayClosingLockServiceImpl.RESOURCE_TYPE,
                    dayId,
                    text.formatted(DATE_FORMAT.format(date), String.join(" ; ", counted)));
        }
    }

    /**
     * E.g. {@code Boutique attendu 225000 Ar (fond du matin 50000 Ar compris, dépenses 25000 Ar déduites), compté
     * 225000 Ar, écart 0 Ar, fond laissé 50000 Ar}.
     */
    private static String description(String label, CashTotals totals, DayClosingCash line) {
        var counted = Objects.requireNonNull(line.getCountedAmount());
        var gap = counted.subtract(totals.expected());
        var details = new ArrayList<String>();
        if (totals.openingFloat().signum() != 0) {
            details.add("fond du matin %s Ar compris".formatted(plain(totals.openingFloat())));
        }
        if (totals.expenses().signum() != 0) {
            details.add("dépenses %s Ar déduites".formatted(plain(totals.expenses())));
        }
        return "%s attendu %s Ar%s, compté %s Ar, écart %s Ar%s"
                .formatted(
                        label,
                        plain(totals.expected()),
                        details.isEmpty() ? "" : " (" + String.join(", ", details) + ")",
                        plain(counted),
                        (gap.signum() > 0 ? "+" : "") + plain(gap),
                        floatLeft(line)
                                + (line.getNote() == null ? "" : ", explication : %s".formatted(line.getNote())));
    }

    /** E.g. {@code , fond laissé 50000 Ar}; empty when nothing stays in the till. */
    static String floatLeft(DayClosingCash line) {
        var left = line.getFloatLeftAmount();
        return left == null || left.signum() == 0 ? "" : ", fond laissé %s Ar".formatted(plain(left));
    }

    /** Amount without useless decimals: {@code 485000}, {@code 1200.5}. */
    static String plain(BigDecimal amount) {
        return amount.stripTrailingZeros().toPlainString();
    }
}
