package org.vvs.valimbavaka.feature.dayclosing.service.impl;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Component;

import org.vvs.valimbavaka.core.exception.BusinessException;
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
    private final JournalService journalService;

    ClosingCashFreezer(
            ReferentialService referentialService,
            ClosingCashReader reader,
            DayClosingCashRepository cashRepository,
            JournalService journalService) {
        this.referentialService = referentialService;
        this.reader = reader;
        this.cashRepository = cashRepository;
        this.journalService = journalService;
    }

    /** 422 naming the locations whose expected cash is not zero and that nobody counted. */
    void freeze(UUID dayId, LocalDate date) {
        var totals = reader.totals(date);
        var saved = reader.saved(dayId);
        var lines = new ArrayList<DayClosingCash>();
        var missing = new ArrayList<String>();
        var counted = new ArrayList<String>();
        for (var location : ClosingLocations.active(referentialService)) {
            var expected = totals.getOrDefault(location.id(), CashTotals.NONE);
            var line = saved.getOrDefault(location.id(), DayClosingCash.create(dayId, location.id(), expected));
            line.freeze(expected);
            lines.add(line);
            var amount = line.getCountedAmount();
            if (amount != null) {
                counted.add(description(location.label(), expected, amount));
            } else if (expected.expected().signum() != 0) {
                missing.add(location.label());
            }
        }
        if (!missing.isEmpty()) {
            throw new BusinessException(
                    "Comptez les espèces avant le verrouillage : " + String.join(", ", missing) + ".");
        }
        cashRepository.saveAll(lines);
        trace(dayId, date, counted);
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

    /** E.g. {@code Boutique attendu 175000 Ar (dépenses 25000 Ar déduites), compté 175000 Ar, écart 0 Ar}. */
    private static String description(String label, CashTotals totals, BigDecimal counted) {
        var gap = counted.subtract(totals.expected());
        var expenses =
                totals.expenses().signum() == 0 ? "" : " (dépenses %s Ar déduites)".formatted(plain(totals.expenses()));
        var sign = gap.signum() > 0 ? "+" : "";
        return "%s attendu %s Ar%s, compté %s Ar, écart %s Ar"
                .formatted(label, plain(totals.expected()), expenses, plain(counted), sign + plain(gap));
    }

    /** Amount without useless decimals: {@code 485000}, {@code 1200.5}. */
    static String plain(BigDecimal amount) {
        return amount.stripTrailingZeros().toPlainString();
    }
}
