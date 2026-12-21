package org.vvs.valimbavaka.feature.user.service.impl;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.UUID;

import org.jspecify.annotations.Nullable;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

import org.vvs.valimbavaka.feature.user.domain.SellerRateChangedEvent;
import org.vvs.valimbavaka.feature.user.domain.SellerTerms;

/** Suites d'un changement des conditions d'une vendeuse : événement du taux (COM-05), trace de l'objectif (COM-04). */
@Component
class SellerTermsChanges {

    private final ApplicationEventPublisher events;

    SellerTermsChanges(ApplicationEventPublisher events) {
        this.events = events;
    }

    /** Un compte qui n'est plus vendeuse garde son dernier taux daté : ses ventes passées restent commissionnées. */
    void publishRate(UUID userId, @Nullable BigDecimal previous, SellerTerms terms) {
        var rate = terms.commissionRate();
        if (rate != null && !isSame(previous, rate)) {
            events.publishEvent(new SellerRateChangedEvent(userId, rate));
        }
    }

    /** Trace du changement d'objectif mensuel (COM-04), vide quand il ne change pas. */
    static String targetChange(@Nullable BigDecimal previous, SellerTerms terms) {
        var current = terms.monthlyTarget();
        if (isSame(previous, current)) {
            return "";
        }
        return " · objectif mensuel : %s → %s Ar".formatted(amountLabel(previous), amountLabel(current));
    }

    private static boolean isSame(@Nullable BigDecimal previous, @Nullable BigDecimal current) {
        return previous == null ? current == null : current != null && previous.compareTo(current) == 0;
    }

    private static String amountLabel(@Nullable BigDecimal amount) {
        return amount == null
                ? "aucun"
                : amount.setScale(2, RoundingMode.HALF_UP).toPlainString();
    }
}
