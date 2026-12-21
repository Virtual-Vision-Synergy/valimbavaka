package org.vvs.valimbavaka.feature.commission.service.impl;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

import org.jspecify.annotations.Nullable;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import org.vvs.valimbavaka.feature.commission.domain.CommissionBase;
import org.vvs.valimbavaka.feature.commission.domain.CommissionRateSource;
import org.vvs.valimbavaka.feature.commission.domain.CommissionRateTerms;
import org.vvs.valimbavaka.feature.commission.dto.ApplicableCommissionRDto;
import org.vvs.valimbavaka.feature.commission.service.CommissionRateResolver;
import org.vvs.valimbavaka.feature.commission.service.SalonServiceCommissionRates;
import org.vvs.valimbavaka.feature.user.service.UserService;

/**
 * Most precise level first, no accumulation (PO decision of 07/11/2026): salon service, then the rule of the channel,
 * then the seller's rate, each as it was in force on the business day (client decision of 21/12/2026). A salon service
 * rate and a seller rate apply to the revenue; a channel rule carries its own base. A seller or a service without any
 * dated rate (record created outside the application) uses its current one.
 */
@Service
@Transactional(readOnly = true)
public class CommissionRateResolverImpl implements CommissionRateResolver {

    private static final BigDecimal ZERO_RATE = new BigDecimal("0.00");

    private final CommissionRateHistory rateHistory;
    private final UserService userService;
    private final ObjectProvider<SalonServiceCommissionRates> salonServiceRates;

    CommissionRateResolverImpl(
            CommissionRateHistory rateHistory,
            UserService userService,
            ObjectProvider<SalonServiceCommissionRates> salonServiceRates) {
        this.rateHistory = rateHistory;
        this.userService = userService;
        this.salonServiceRates = salonServiceRates;
    }

    @Override
    public ApplicableCommissionRDto resolve(
            UUID sellerId, UUID salesChannelId, @Nullable UUID salonServiceId, LocalDate date) {
        var salonService = applicable(salonServiceTerms(salonServiceId, date), CommissionRateSource.SALON_SERVICE);
        if (salonService != null) {
            return salonService;
        }
        var channelTerms = rateHistory
                .inForce(CommissionRateSource.SALES_CHANNEL, salesChannelId, date)
                .orElse(CommissionRateTerms.NO_RATE);
        var channel = applicable(channelTerms, CommissionRateSource.SALES_CHANNEL);
        if (channel != null) {
            return channel;
        }
        var seller = applicable(sellerTerms(sellerId, date), CommissionRateSource.SELLER);
        return seller != null
                ? seller
                : new ApplicableCommissionRDto(ZERO_RATE, CommissionBase.REVENUE, CommissionRateSource.NONE, null);
    }

    private CommissionRateTerms sellerTerms(UUID sellerId, LocalDate date) {
        return rateHistory
                .inForce(CommissionRateSource.SELLER, sellerId, date)
                .orElseGet(() -> CommissionRateTerms.onRevenue(
                        userService.getUserById(sellerId).commissionRate()));
    }

    /** No rate when no service is sold. */
    private CommissionRateTerms salonServiceTerms(@Nullable UUID salonServiceId, LocalDate date) {
        if (salonServiceId == null) {
            return CommissionRateTerms.NO_RATE;
        }
        return rateHistory
                .inForce(CommissionRateSource.SALON_SERVICE, salonServiceId, date)
                .orElseGet(() -> currentServiceTerms(salonServiceId));
    }

    private CommissionRateTerms currentServiceTerms(UUID salonServiceId) {
        var rates = salonServiceRates.getIfAvailable();
        return rates == null
                ? CommissionRateTerms.NO_RATE
                : CommissionRateTerms.onRevenue(rates.findRate(salonServiceId).orElse(null));
    }

    /** {@code null} when the level gives no rate: the next one decides. */
    private static @Nullable ApplicableCommissionRDto applicable(
            CommissionRateTerms terms, CommissionRateSource source) {
        var rate = terms.rate();
        var base = terms.base();
        return rate == null || base == null ? null : new ApplicableCommissionRDto(rate, base, source, terms.ruleId());
    }
}
