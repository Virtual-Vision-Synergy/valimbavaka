package org.vvs.valimbavaka.feature.dayclosing.service.impl;

import java.util.ArrayList;
import java.util.List;

import org.vvs.valimbavaka.core.exception.BusinessException;
import org.vvs.valimbavaka.feature.dayclosing.domain.CashTotals;
import org.vvs.valimbavaka.feature.dayclosing.domain.ClosingCountStatus;

/** What prevents the lock on the cash side, location by location; the first kind of problem is told. */
final class CashProblems {

    private final boolean blind;
    private final List<String> missing = new ArrayList<>();
    private final List<String> toRecount = new ArrayList<>();
    private final List<String> unexplained = new ArrayList<>();

    /** @param blind the user who locks does not see the expected cash: a gap needs a recount, then an explanation */
    CashProblems(boolean blind) {
        this.blind = blind;
    }

    void check(String label, ClosingCountStatus status, CashTotals totals) {
        if (status == ClosingCountStatus.NOT_COUNTED && totals.expected().signum() != 0) {
            missing.add(label);
        } else if (status == ClosingCountStatus.MOVED || (blind && status == ClosingCountStatus.RECOUNT)) {
            toRecount.add(label);
        } else if (blind && status == ClosingCountStatus.UNEXPLAINED) {
            unexplained.add(label);
        }
    }

    void refuse() {
        refuse("Comptez les espèces avant le verrouillage : ", missing);
        refuse("La caisse est à recompter avant le verrouillage : ", toRecount);
        refuse("Expliquez l'écart de caisse avant le verrouillage : ", unexplained);
    }

    private static void refuse(String message, List<String> labels) {
        if (!labels.isEmpty()) {
            throw new BusinessException(message + String.join(", ", labels) + ".");
        }
    }
}
