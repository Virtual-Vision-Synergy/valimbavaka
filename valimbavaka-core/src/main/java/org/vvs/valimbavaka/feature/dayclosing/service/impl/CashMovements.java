package org.vvs.valimbavaka.feature.dayclosing.service.impl;

import java.math.BigDecimal;
import java.util.Map;
import java.util.UUID;

import org.vvs.valimbavaka.feature.withdrawal.dto.WithdrawalPreparationRDto;

/**
 * Where some amounts of a day come from, by location.
 *
 * @param carriedOver part of the opening float that the last closing still had to hand over (JR-12)
 * @param returned prepared cash put back in the till that day (DEP-04)
 * @param preparations withdrawals prepared by the closing of the day (DEP-04)
 * @param usualFloats float kept the last evening some cash was put aside for the owner (JR-14)
 */
record CashMovements(
        Map<UUID, BigDecimal> carriedOver,
        Map<UUID, BigDecimal> returned,
        Map<UUID, WithdrawalPreparationRDto> preparations,
        Map<UUID, BigDecimal> usualFloats) {

    BigDecimal carriedOver(UUID locationId) {
        return carriedOver.getOrDefault(locationId, BigDecimal.ZERO);
    }

    BigDecimal returned(UUID locationId) {
        return returned.getOrDefault(locationId, BigDecimal.ZERO);
    }
}
