package org.vvs.valimbavaka.feature.dayclosing.service.impl;

import java.util.ArrayList;
import java.util.List;

import org.vvs.valimbavaka.core.exception.BusinessException;
import org.vvs.valimbavaka.feature.dayclosing.domain.CashTotals;
import org.vvs.valimbavaka.feature.dayclosing.domain.ClosingCountStatus;

/** What prevents the lock on the cash side, location by location; the first kind of problem is told. */
final class CashProblems {

    private final List<String> missing = new ArrayList<>();
    private final List<String> toRecount = new ArrayList<>();

    void check(String label, ClosingCountStatus status, CashTotals totals) {
        if (status == ClosingCountStatus.NOT_COUNTED && totals.expected().signum() != 0) {
            missing.add(label);
        } else if (status == ClosingCountStatus.MOVED) {
            toRecount.add(label);
        }
    }

    void refuse() {
        refuse("Comptez les espèces avant le verrouillage : ", missing);
        refuse("La caisse est à recompter avant le verrouillage : ", toRecount);
    }

    private static void refuse(String message, List<String> labels) {
        if (!labels.isEmpty()) {
            throw new BusinessException(message + String.join(", ", labels) + ".");
        }
    }
}
