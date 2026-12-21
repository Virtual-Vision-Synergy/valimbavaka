package org.vvs.valimbavaka.feature.dayclosing.service.impl;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Component;

import org.vvs.valimbavaka.feature.dayclosing.domain.CashTotals;
import org.vvs.valimbavaka.feature.dayclosing.domain.DayClosingCash;
import org.vvs.valimbavaka.feature.dayclosing.repository.DayClosingCashRepository;
import org.vvs.valimbavaka.feature.sale.dto.SalePaymentTotalRDto;
import org.vvs.valimbavaka.feature.sale.service.SalePaymentService;

/** Reads the cash of a day by location: what the sales brought in and what was saved. */
@Component
class ClosingCashReader {

    private final SalePaymentService salePaymentService;
    private final DayClosingCashRepository cashRepository;

    ClosingCashReader(SalePaymentService salePaymentService, DayClosingCashRepository cashRepository) {
        this.salePaymentService = salePaymentService;
        this.cashRepository = cashRepository;
    }

    /** A location without payment is absent. */
    Map<UUID, CashTotals> totals(LocalDate day) {
        var totals = new HashMap<UUID, CashTotals>();
        for (var payment : salePaymentService.getPaymentTotals(day)) {
            totals.merge(payment.stockLocationId(), toTotals(payment), CashTotals::plus);
        }
        return totals;
    }

    /** Lines saved for the day, by location. */
    Map<UUID, DayClosingCash> saved(UUID dayId) {
        return cashRepository.findByBusinessDayId(dayId).stream()
                .collect(Collectors.toMap(DayClosingCash::getLocationId, Function.identity()));
    }

    /** The payments on delivery are cash collected by the driver, handed over with the till (LIV-03). */
    private static CashTotals toTotals(SalePaymentTotalRDto payment) {
        return switch (payment.paymentMethod()) {
            case CASH, ON_DELIVERY -> new CashTotals(payment.amount(), BigDecimal.ZERO);
            case MVOLA, ORANGE_MONEY, CARD -> new CashTotals(BigDecimal.ZERO, payment.amount());
        };
    }
}
