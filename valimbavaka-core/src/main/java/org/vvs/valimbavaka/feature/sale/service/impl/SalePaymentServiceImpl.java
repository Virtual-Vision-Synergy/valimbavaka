package org.vvs.valimbavaka.feature.sale.service.impl;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import org.vvs.valimbavaka.feature.sale.domain.PaymentMethod;
import org.vvs.valimbavaka.feature.sale.dto.SaleMethodSummaryRDto;
import org.vvs.valimbavaka.feature.sale.dto.SaleMethodTotalRDto;
import org.vvs.valimbavaka.feature.sale.dto.SalePaymentTotalRDto;
import org.vvs.valimbavaka.feature.sale.repository.SalePaymentRepository;
import org.vvs.valimbavaka.feature.sale.service.SalePaymentService;
import org.vvs.valimbavaka.shared.operation.OperationStatus;

@Service
@Transactional(readOnly = true)
public class SalePaymentServiceImpl implements SalePaymentService {

    /** A sale reversed after its day was closed still counts on its own day. */
    private static final Set<OperationStatus> COUNTED = Set.of(OperationStatus.VALIDATED, OperationStatus.REVERSED);

    private final SalePaymentRepository salePaymentRepository;

    SalePaymentServiceImpl(SalePaymentRepository salePaymentRepository) {
        this.salePaymentRepository = salePaymentRepository;
    }

    @Override
    public List<SalePaymentTotalRDto> getPaymentTotals(LocalDate day) {
        var totals = new LinkedHashMap<Key, BigDecimal>();
        for (var sold : salePaymentRepository.recordedOn(day, COUNTED)) {
            totals.merge(Key.of(sold), sold.amount(), BigDecimal::add);
        }
        for (var refunded : salePaymentRepository.refundedOn(day)) {
            totals.merge(Key.of(refunded), refunded.amount().negate(), BigDecimal::add);
        }
        return totals.entrySet().stream()
                .map(entry -> new SalePaymentTotalRDto(
                        entry.getKey().stockLocationId(), entry.getKey().method(), entry.getValue()))
                .toList();
    }

    @Override
    public List<SaleMethodSummaryRDto> getMethodSummary(
            LocalDate day, @Nullable UUID salesChannelId, @Nullable UUID sellerId) {
        var sold = byMethod(salePaymentRepository.recordedByMethod(day, COUNTED, salesChannelId, sellerId));
        var refunded = byMethod(salePaymentRepository.refundedByMethod(day, salesChannelId, sellerId));
        return Arrays.stream(PaymentMethod.values())
                .filter(method -> sold.containsKey(method) || refunded.containsKey(method))
                .map(method -> toSummary(method, sold.get(method), refunded.get(method)))
                .toList();
    }

    private static Map<PaymentMethod, SaleMethodTotalRDto> byMethod(List<SaleMethodTotalRDto> totals) {
        return totals.stream().collect(Collectors.toMap(SaleMethodTotalRDto::paymentMethod, Function.identity()));
    }

    private static SaleMethodSummaryRDto toSummary(
            PaymentMethod method, @Nullable SaleMethodTotalRDto sold, @Nullable SaleMethodTotalRDto refunded) {
        return new SaleMethodSummaryRDto(
                method,
                sold == null ? 0 : sold.count(),
                sold == null ? BigDecimal.ZERO : sold.amount(),
                refunded == null ? BigDecimal.ZERO : refunded.amount());
    }

    private record Key(UUID stockLocationId, PaymentMethod method) {

        static Key of(SalePaymentTotalRDto total) {
            return new Key(total.stockLocationId(), total.paymentMethod());
        }
    }
}
