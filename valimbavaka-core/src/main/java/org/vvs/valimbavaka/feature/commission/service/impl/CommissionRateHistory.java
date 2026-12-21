package org.vvs.valimbavaka.feature.commission.service.impl;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;

import org.vvs.valimbavaka.core.exception.BusinessException;
import org.vvs.valimbavaka.feature.commission.domain.CommissionRatePeriod;
import org.vvs.valimbavaka.feature.commission.domain.CommissionRateSource;
import org.vvs.valimbavaka.feature.commission.domain.CommissionRateTerms;
import org.vvs.valimbavaka.feature.commission.domain.CommissionRule;
import org.vvs.valimbavaka.feature.commission.repository.CommissionRatePeriodRepository;
import org.vvs.valimbavaka.feature.commission.service.SalonServiceRateRecorder;

/**
 * Dated commission rates (COM-05, client decision of 21/12/2026): each sale keeps the rate in force on its business
 * day. A change replaces what was in force from its effective date on, in the caller's transaction; a second change on
 * the same day replaces the first.
 */
@Component
class CommissionRateHistory implements SalonServiceRateRecorder {

    /** Business day of the shop: Madagascar time, like the business days stored on the commissions. */
    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Indian/Antananarivo");

    private final CommissionRatePeriodRepository periodRepository;
    private final Clock clock;

    CommissionRateHistory(CommissionRatePeriodRepository periodRepository, Clock clock) {
        this.periodRepository = periodRepository;
        this.clock = clock;
    }

    LocalDate today() {
        return LocalDate.now(clock.withZone(BUSINESS_ZONE));
    }

    /** Effective date asked for a rule, today by default; 422 in the future. */
    LocalDate effectiveDate(@Nullable LocalDate requested) {
        var today = today();
        if (requested == null) {
            return today;
        }
        if (requested.isAfter(today)) {
            throw new BusinessException("La date d'effet ne peut pas être dans le futur.");
        }
        return requested;
    }

    /** What a target gave on {@code date}; empty when nothing was ever recorded for it on or before that date. */
    Optional<CommissionRateTerms> inForce(CommissionRateSource origin, UUID targetId, LocalDate date) {
        return periodRepository
                .findFirstByOriginAndTargetIdAndEffectiveFromLessThanEqualOrderByEffectiveFromDesc(
                        origin, targetId, date)
                .map(CommissionRatePeriod::terms);
    }

    void recordSellerRate(UUID sellerId, BigDecimal rate) {
        replaceFrom(CommissionRateSource.SELLER, sellerId, today(), CommissionRateTerms.onRevenue(rate));
    }

    @Override
    public void recordSalonServiceRate(UUID salonServiceId, @Nullable BigDecimal rate) {
        var terms = CommissionRateTerms.onRevenue(rate);
        replaceFrom(CommissionRateSource.SALON_SERVICE, salonServiceId, today(), terms);
    }

    /** The rule governs its channel from {@code from} on; false if it already did with the same rate and base. */
    boolean applyRule(CommissionRule rule, LocalDate from) {
        var terms = CommissionRateTerms.ofRule(rule);
        return replaceFrom(CommissionRateSource.SALES_CHANNEL, rule.getSalesChannelId(), from, terms);
    }

    /**
     * The rule no longer governs the channel from {@code from} on (deactivation, move to another channel); what other
     * rules gave the channel in the meantime is kept.
     */
    void withdrawRule(UUID ruleId, UUID salesChannelId, LocalDate from) {
        var origin = CommissionRateSource.SALES_CHANNEL;
        var inForce = CommissionRateTerms.NO_RATE;
        var startsThatDay = false;
        for (var period : periodRepository.findByOriginAndTargetIdOrderByEffectiveFrom(origin, salesChannelId)) {
            if (period.getEffectiveFrom().isBefore(from)) {
                inForce = period.terms();
                continue;
            }
            startsThatDay |= period.getEffectiveFrom().equals(from);
            if (ruleId.equals(period.getRuleId())) {
                period.replaceTerms(CommissionRateTerms.NO_RATE);
            }
        }
        if (!startsThatDay && ruleId.equals(inForce.ruleId())) {
            periodRepository.save(
                    CommissionRatePeriod.starting(origin, salesChannelId, from, CommissionRateTerms.NO_RATE));
        }
    }

    /**
     * Date since which each active rule applies its current rate and base. A rule already in force when the history was
     * created is absent, like an inactive one.
     */
    Map<UUID, LocalDate> inForceSince(Collection<CommissionRule> rules) {
        var channelIds = rules.stream()
                .filter(CommissionRule::isActive)
                .map(CommissionRule::getSalesChannelId)
                .toList();
        if (channelIds.isEmpty()) {
            return Map.of();
        }
        var last = new HashMap<UUID, CommissionRatePeriod>();
        periodRepository
                .findByOriginAndTargetIdInOrderByEffectiveFrom(CommissionRateSource.SALES_CHANNEL, channelIds)
                .forEach(period -> last.merge(period.getTargetId(), period, CommissionRateHistory::startOf));
        var since = new HashMap<UUID, LocalDate>();
        for (var period : last.values()) {
            var ruleId = period.getRuleId();
            if (ruleId != null && period.getEffectiveFrom().isAfter(CommissionRatePeriod.ORIGIN)) {
                since.put(ruleId, period.getEffectiveFrom());
            }
        }
        return since;
    }

    /** Two consecutive periods with the same terms are one: the first gives the start. */
    private static CommissionRatePeriod startOf(CommissionRatePeriod previous, CommissionRatePeriod next) {
        return previous.terms().equals(next.terms()) ? previous : next;
    }

    /** Returns whether the rate of any day changed. */
    private boolean replaceFrom(CommissionRateSource origin, UUID targetId, LocalDate from, CommissionRateTerms terms) {
        @Nullable CommissionRateTerms inForce = null;
        var startsThatDay = false;
        var changed = false;
        for (var period : periodRepository.findByOriginAndTargetIdOrderByEffectiveFrom(origin, targetId)) {
            if (period.getEffectiveFrom().isBefore(from)) {
                inForce = period.terms();
            } else {
                startsThatDay |= period.getEffectiveFrom().equals(from);
                changed |= period.replaceTerms(terms);
            }
        }
        if (startsThatDay || terms.equals(inForce)) {
            return changed;
        }
        periodRepository.save(CommissionRatePeriod.starting(origin, targetId, from, terms));
        return true;
    }
}
