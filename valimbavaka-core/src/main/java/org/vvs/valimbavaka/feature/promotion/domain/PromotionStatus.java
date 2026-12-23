package org.vvs.valimbavaka.feature.promotion.domain;

/** Status deduced from the period, the business day and a possible stop (never stored). */
public enum PromotionStatus {
    SCHEDULED,
    ACTIVE,
    ENDED
}
