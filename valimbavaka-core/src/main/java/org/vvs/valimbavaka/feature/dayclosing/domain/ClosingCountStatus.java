package org.vvs.valimbavaka.feature.dayclosing.domain;

/** Where a line of the closing stands, stock or cash (JR-09). */
public enum ClosingCountStatus {
    /** Nobody counted it. */
    NOT_COUNTED,
    /** The first blind count differs from the expected amount: count again before seeing the gap. */
    RECOUNT,
    /** Something was sold, moved or paid since the count: what was counted no longer says anything. */
    MOVED,
    /** The gap is confirmed and waits for its explanation. */
    UNEXPLAINED,
    EXPLAINED,
    /** Counted, without gap. */
    MATCHED;

    /** True when the expected amount may be shown to the user who counts blind. */
    public boolean revealsExpected() {
        return this == UNEXPLAINED || this == EXPLAINED || this == MATCHED;
    }
}
