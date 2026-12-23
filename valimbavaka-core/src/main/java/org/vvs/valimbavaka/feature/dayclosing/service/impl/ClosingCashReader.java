package org.vvs.valimbavaka.feature.dayclosing.service.impl;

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
import org.vvs.valimbavaka.feature.expense.service.ExpenseService;
import org.vvs.valimbavaka.feature.sale.dto.SalePaymentTotalRDto;
import org.vvs.valimbavaka.feature.sale.service.SalePaymentService;

/** Reads the cash of a day by location: what the sales brought in, what the expenses took out, what was saved. */
@Component
class ClosingCashReader {

    private final SalePaymentService salePaymentService;
    private final ExpenseService expenseService;
    private final DayClosingCashRepository cashRepository;

    ClosingCashReader(
            SalePaymentService salePaymentService,
            ExpenseService expenseService,
            DayClosingCashRepository cashRepository) {
        this.salePaymentService = salePaymentService;
        this.expenseService = expenseService;
        this.cashRepository = cashRepository;
    }

    /** A location without payment nor cash expense is absent. */
    Map<UUID, CashTotals> totals(LocalDate day) {
        var totals = new HashMap<UUID, CashTotals>();
        for (var payment : salePaymentService.getPaymentTotals(day)) {
            totals.merge(payment.stockLocationId(), toTotals(payment), CashTotals::plus);
        }
        expenseService
                .getCashTotals(day)
                .forEach((locationId, amount) ->
                        totals.merge(locationId, CashTotals.ofExpenses(amount), CashTotals::plus));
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
            case CASH, ON_DELIVERY -> CashTotals.ofCash(payment.amount());
            case MVOLA, ORANGE_MONEY, CARD -> CashTotals.ofOtherMethods(payment.amount());
        };
    }
}
