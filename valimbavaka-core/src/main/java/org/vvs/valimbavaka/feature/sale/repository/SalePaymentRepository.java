package org.vvs.valimbavaka.feature.sale.repository;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

import org.jspecify.annotations.Nullable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;

import org.vvs.valimbavaka.feature.sale.domain.Sale;
import org.vvs.valimbavaka.feature.sale.dto.SaleMethodTotalRDto;
import org.vvs.valimbavaka.feature.sale.dto.SalePaymentTotalRDto;
import org.vvs.valimbavaka.shared.operation.OperationStatus;

/** Amounts of the sales by stock location and payment method (JR-06). Read only: no save, no delete (JNL-02). */
public interface SalePaymentRepository extends Repository<Sale, UUID> {

    /** Totals of the sales of the business day having one of the statuses. */
    @Query("""
            select new org.vvs.valimbavaka.feature.sale.dto.SalePaymentTotalRDto(
                s.stockLocationId, p.paymentMethod, sum(p.amount))
            from Sale s join s.payments p
            where s.businessDate = :day and s.status in :statuses
            group by s.stockLocationId, p.paymentMethod
            """)
    List<SalePaymentTotalRDto> recordedOn(LocalDate day, Collection<OperationStatus> statuses);

    /** Totals of the earlier sales refunded by a credit note of the business day (FAC-04). */
    @Query("""
            select new org.vvs.valimbavaka.feature.sale.dto.SalePaymentTotalRDto(
                s.stockLocationId, p.paymentMethod, sum(p.amount))
            from Sale s join s.payments p
            where s.reversedOn = :day
            group by s.stockLocationId, p.paymentMethod
            """)
    List<SalePaymentTotalRDto> refundedOn(LocalDate day);

    /** The sales of {@link #recordedOn} by payment method only, of one channel or seller; {@code null} = all. */
    @Query("""
            select new org.vvs.valimbavaka.feature.sale.dto.SaleMethodTotalRDto(
                p.paymentMethod, count(distinct s.id), sum(p.amount))
            from Sale s join s.payments p
            where s.businessDate = :day and s.status in :statuses
              and (:salesChannelId is null or s.salesChannelId = :salesChannelId)
              and (:sellerId is null or s.sellerId = :sellerId)
            group by p.paymentMethod
            """)
    List<SaleMethodTotalRDto> recordedByMethod(
            LocalDate day,
            Collection<OperationStatus> statuses,
            @Nullable UUID salesChannelId,
            @Nullable UUID sellerId);

    /** The refunds of {@link #refundedOn} by payment method only, of one channel or seller; {@code null} = all. */
    @Query("""
            select new org.vvs.valimbavaka.feature.sale.dto.SaleMethodTotalRDto(
                p.paymentMethod, count(distinct s.id), sum(p.amount))
            from Sale s join s.payments p
            where s.reversedOn = :day
              and (:salesChannelId is null or s.salesChannelId = :salesChannelId)
              and (:sellerId is null or s.sellerId = :sellerId)
            group by p.paymentMethod
            """)
    List<SaleMethodTotalRDto> refundedByMethod(LocalDate day, @Nullable UUID salesChannelId, @Nullable UUID sellerId);
}
