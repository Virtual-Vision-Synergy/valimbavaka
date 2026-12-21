package org.vvs.valimbavaka.feature.commission.service.impl;

import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import org.vvs.valimbavaka.feature.user.domain.SellerRateChangedEvent;

/**
 * Dates the rate of a seller when her user record is created or changed (COM-05). Synchronous listener: it runs in the
 * transaction of the change, so a rate never changes without its history.
 */
@Component
public class SellerRateListener {

    private final CommissionRateHistory rateHistory;

    SellerRateListener(CommissionRateHistory rateHistory) {
        this.rateHistory = rateHistory;
    }

    @EventListener
    public void onSellerRateChanged(SellerRateChangedEvent event) {
        rateHistory.recordSellerRate(event.sellerId(), event.rate());
    }
}
