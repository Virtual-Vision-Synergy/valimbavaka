package org.vvs.valimbavaka.feature.dayclosing.domain;

/** Where a line of the closing stands, stock or cash (JR-09). */
public enum ClosingCountStatus {
    /** Nobody counted it. */
    NOT_COUNTED,
    /** Something was sold, moved or paid since the count: what was counted no longer says anything. */
    MOVED,
    /** The gap waits for its explanation. */
    UNEXPLAINED,
    EXPLAINED,
    /** Counted, without gap. */
    MATCHED
}
