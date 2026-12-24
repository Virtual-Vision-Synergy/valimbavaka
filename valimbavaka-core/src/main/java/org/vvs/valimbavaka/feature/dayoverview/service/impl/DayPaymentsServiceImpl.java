package org.vvs.valimbavaka.feature.dayoverview.service.impl;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import org.vvs.valimbavaka.feature.day.domain.DayStatus;
import org.vvs.valimbavaka.feature.day.service.BusinessDayService;
import org.vvs.valimbavaka.feature.dayoverview.dto.DayPaymentRDto;
import org.vvs.valimbavaka.feature.dayoverview.dto.DayPaymentsRDto;
import org.vvs.valimbavaka.feature.dayoverview.service.DayPaymentsService;
import org.vvs.valimbavaka.feature.sale.domain.PaymentMethod;
import org.vvs.valimbavaka.feature.sale.domain.SaleFilter;
import org.vvs.valimbavaka.feature.sale.dto.SaleMethodSummaryRDto;
import org.vvs.valimbavaka.feature.sale.service.SalePaymentService;
import org.vvs.valimbavaka.feature.salonservice.domain.ServicePayment;
import org.vvs.valimbavaka.feature.salonservice.service.ServicePaymentService;
import org.vvs.valimbavaka.security.CurrentPermissions;

@Service
@Transactional(readOnly = true)
public class DayPaymentsServiceImpl implements DayPaymentsService {

    /** Permission of the users who may know the expected cash before the till is counted (JR-09). */
    static final String SEES_EXPECTED_CASH = "days.review-gaps";

    /** Money that ends up in the till: the driver hands over what is paid on delivery (LIV-03). */
    private static final Set<PaymentMethod> CASH_METHODS = Set.of(PaymentMethod.CASH, PaymentMethod.ON_DELIVERY);

    private final BusinessDayService businessDayService;
    private final SalePaymentService salePaymentService;
    private final ServicePaymentService servicePaymentService;
    private final Clock clock;

    DayPaymentsServiceImpl(
            BusinessDayService businessDayService,
            SalePaymentService salePaymentService,
            ServicePaymentService servicePaymentService,
            Clock clock) {
        this.businessDayService = businessDayService;
        this.salePaymentService = salePaymentService;
        this.servicePaymentService = servicePaymentService;
        this.clock = clock;
    }

    @Override
    public DayPaymentsRDto getPayments(SaleFilter filter) {
        var requested = filter.businessDate();
        var date = requested != null ? requested : LocalDate.now(clock.withZone(DayLiveServiceImpl.BUSINESS_ZONE));
        var sales = new EnumMap<PaymentMethod, SaleMethodSummaryRDto>(PaymentMethod.class);
        for (var total : salePaymentService.getMethodSummary(date, filter.salesChannelId(), filter.sellerId())) {
            sales.put(total.paymentMethod(), total);
        }
        var filtered = filter.salesChannelId() != null || filter.sellerId() != null;
        var services = filtered ? Map.<PaymentMethod, BigDecimal>of() : services(date);
        var hidden = isCashHidden(date);
        var payments = new ArrayList<DayPaymentRDto>();
        for (var method : PaymentMethod.values()) {
            if (sales.containsKey(method) || services.containsKey(method)) {
                var line = line(method, sales.get(method), services.getOrDefault(method, BigDecimal.ZERO));
                payments.add(hidden && CASH_METHODS.contains(method) ? line.masked() : line);
            }
        }
        return new DayPaymentsRDto(date, hidden, List.copyOf(payments));
    }

    private static DayPaymentRDto line(
            PaymentMethod method, @Nullable SaleMethodSummaryRDto sales, BigDecimal services) {
        if (sales == null) {
            return new DayPaymentRDto(method, 0, BigDecimal.ZERO, BigDecimal.ZERO, services, services);
        }
        var net = sales.sold().add(services).subtract(sales.refunded());
        return new DayPaymentRDto(method, sales.salesCount(), sales.sold(), sales.refunded(), services, net);
    }

    /** The till of a day still open is counted blind: its cash is told once the day is closed. */
    private boolean isCashHidden(LocalDate date) {
        if (CurrentPermissions.has(SEES_EXPECTED_CASH)) {
            return false;
        }
        var day = businessDayService.findDay(date);
        return day != null && day.status() == DayStatus.OPEN;
    }

    private Map<PaymentMethod, BigDecimal> services(LocalDate date) {
        var totals = new EnumMap<PaymentMethod, BigDecimal>(PaymentMethod.class);
        for (var total : servicePaymentService.getPaymentTotals(date)) {
            totals.merge(toPaymentMethod(total.paymentMethod()), total.amount(), BigDecimal::add);
        }
        return totals;
    }

    private static PaymentMethod toPaymentMethod(ServicePayment payment) {
        return switch (payment) {
            case CASH -> PaymentMethod.CASH;
            case MVOLA -> PaymentMethod.MVOLA;
            case ORANGE_MONEY -> PaymentMethod.ORANGE_MONEY;
            case CARD -> PaymentMethod.CARD;
        };
    }
}
