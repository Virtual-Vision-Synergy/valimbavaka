package org.vvs.valimbavaka.feature.dayclosing.service.impl;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Component;

import org.vvs.valimbavaka.feature.day.dto.BusinessDayRDto;
import org.vvs.valimbavaka.feature.day.service.BusinessDayService;
import org.vvs.valimbavaka.feature.dayclosing.domain.CashTotals;
import org.vvs.valimbavaka.feature.dayclosing.domain.DayClosingCash;
import org.vvs.valimbavaka.feature.dayclosing.domain.DayNet;
import org.vvs.valimbavaka.feature.dayclosing.repository.DayClosingCashRepository;
import org.vvs.valimbavaka.feature.expense.service.ExpenseService;
import org.vvs.valimbavaka.feature.sale.dto.SalePaymentTotalRDto;
import org.vvs.valimbavaka.feature.sale.service.SalePaymentService;
import org.vvs.valimbavaka.feature.salonservice.domain.ServicePayment;
import org.vvs.valimbavaka.feature.salonservice.dto.ServicePaymentTotalRDto;
import org.vvs.valimbavaka.feature.salonservice.service.ServicePaymentService;
import org.vvs.valimbavaka.feature.withdrawal.service.WithdrawalPreparationService;
import org.vvs.valimbavaka.feature.withdrawal.service.WithdrawalService;

/** Reads the cash of a day by location: what the sales and services brought in, what was taken out, what was saved. */
@Component
class ClosingCashReader {

    private final BusinessDayService businessDayService;
    private final SalePaymentService salePaymentService;
    private final ServicePaymentService servicePaymentService;
    private final ExpenseService expenseService;
    private final WithdrawalService withdrawalService;
    private final WithdrawalPreparationService preparationService;
    private final DayClosingCashRepository cashRepository;

    ClosingCashReader(
            BusinessDayService businessDayService,
            SalePaymentService salePaymentService,
            ServicePaymentService servicePaymentService,
            ExpenseService expenseService,
            WithdrawalService withdrawalService,
            WithdrawalPreparationService preparationService,
            DayClosingCashRepository cashRepository) {
        this.businessDayService = businessDayService;
        this.salePaymentService = salePaymentService;
        this.servicePaymentService = servicePaymentService;
        this.expenseService = expenseService;
        this.withdrawalService = withdrawalService;
        this.preparationService = preparationService;
        this.cashRepository = cashRepository;
    }

    /** A location without opening float, payment nor cash expense is absent; the services pay in the shop (SRV-05). */
    Map<UUID, CashTotals> totals(LocalDate day) {
        var totals = new HashMap<UUID, CashTotals>();
        for (var payment : salePaymentService.getPaymentTotals(day)) {
            totals.merge(payment.stockLocationId(), toTotals(payment), CashTotals::plus);
        }
        for (var payment : servicePaymentService.getPaymentTotals(day)) {
            totals.merge(payment.stockLocationId(), toTotals(payment), CashTotals::plus);
        }
        expenseService
                .getCashTotals(day)
                .forEach((locationId, amount) ->
                        totals.merge(locationId, CashTotals.ofExpenses(amount), CashTotals::plus));
        withdrawalService
                .getCashTotals(day)
                .forEach((locationId, amount) ->
                        totals.merge(locationId, CashTotals.ofWithdrawals(amount), CashTotals::plus));
        preparationService
                .getReturnedTotals(day)
                .forEach((locationId, amount) ->
                        totals.merge(locationId, CashTotals.ofWithdrawals(amount.negate()), CashTotals::plus));
        preparationService
                .getPreparations(day)
                .forEach((locationId, preparation) ->
                        totals.merge(locationId, CashTotals.ofPrepared(preparation.amount()), CashTotals::plus));
        openingFloats(day)
                .forEach((locationId, amount) ->
                        totals.merge(locationId, CashTotals.ofOpeningFloat(amount), CashTotals::plus));
        return totals;
    }

    /** Every location and payment method together; a closed day no longer moves, its sales and expenses are kept. */
    DayNet net(LocalDate day) {
        var sales = salePaymentService.getPaymentTotals(day).stream()
                .map(SalePaymentTotalRDto::amount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        return new DayNet(sales, expenseService.getSummary(day, day).total());
    }

    /** Cash the last closing left in each till; a location that was not counted starts from nothing. */
    private Map<UUID, BigDecimal> openingFloats(LocalDate day) {
        return lastClosing(day, DayClosingCash::leftForTheNextDay);
    }

    CashMovements movements(BusinessDayRDto day) {
        var date = day.businessDate();
        return new CashMovements(
                lastClosing(date, DayClosingCash::getToHandOverAmount),
                preparationService.getReturnedTotals(date),
                preparationService.getPreparations(date),
                usualFloats(day.id()));
    }

    /** Float written the last evening some cash was put aside, by location (JR-14). */
    private Map<UUID, BigDecimal> usualFloats(UUID dayId) {
        return cashRepository.findLastWithCashPutAside(dayId).stream()
                .filter(line -> line.getFloatLeftAmount() != null)
                .collect(Collectors.toMap(
                        DayClosingCash::getLocationId, DayClosingCash::getFloatLeftAmount, (first, same) -> first));
    }

    private Map<UUID, BigDecimal> lastClosing(LocalDate day, Function<DayClosingCash, BigDecimal> amount) {
        var previous = businessDayService.findLastClosedDayBefore(day);
        return previous == null
                ? Map.of()
                : cashRepository.findByBusinessDayId(previous.id()).stream()
                        .filter(line -> amount.apply(line).signum() > 0)
                        .collect(Collectors.toMap(DayClosingCash::getLocationId, amount));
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

    private static CashTotals toTotals(ServicePaymentTotalRDto payment) {
        return payment.paymentMethod() == ServicePayment.CASH
                ? CashTotals.ofCash(payment.amount())
                : CashTotals.ofOtherMethods(payment.amount());
    }
}
