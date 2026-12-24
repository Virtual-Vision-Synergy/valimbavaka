package org.vvs.valimbavaka.feature.dayoverview.service.impl;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import org.vvs.valimbavaka.feature.dayoverview.dto.DayPaymentRDto;
import org.vvs.valimbavaka.feature.dayoverview.dto.DayPaymentsRDto;
import org.vvs.valimbavaka.feature.dayoverview.service.DayPaymentsService;
import org.vvs.valimbavaka.feature.sale.domain.PaymentMethod;
import org.vvs.valimbavaka.feature.sale.domain.SaleFilter;
import org.vvs.valimbavaka.feature.sale.dto.SaleMethodSummaryRDto;
import org.vvs.valimbavaka.feature.sale.service.SalePaymentService;
import org.vvs.valimbavaka.feature.salonservice.domain.ServicePayment;
import org.vvs.valimbavaka.feature.salonservice.service.ServicePaymentService;

@Service
@Transactional(readOnly = true)
public class DayPaymentsServiceImpl implements DayPaymentsService {

    private final SalePaymentService salePaymentService;
    private final ServicePaymentService servicePaymentService;
    private final Clock clock;

    DayPaymentsServiceImpl(
            SalePaymentService salePaymentService, ServicePaymentService servicePaymentService, Clock clock) {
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
        var payments = new ArrayList<DayPaymentRDto>();
        for (var method : PaymentMethod.values()) {
            if (sales.containsKey(method) || services.containsKey(method)) {
                payments.add(line(method, sales.get(method), services.getOrDefault(method, BigDecimal.ZERO)));
            }
        }
        return new DayPaymentsRDto(date, List.copyOf(payments));
    }

    private static DayPaymentRDto line(
            PaymentMethod method, @Nullable SaleMethodSummaryRDto sales, BigDecimal services) {
        if (sales == null) {
            return new DayPaymentRDto(method, 0, BigDecimal.ZERO, BigDecimal.ZERO, services, services);
        }
        var net = sales.sold().add(services).subtract(sales.refunded());
        return new DayPaymentRDto(method, sales.salesCount(), sales.sold(), sales.refunded(), services, net);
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
