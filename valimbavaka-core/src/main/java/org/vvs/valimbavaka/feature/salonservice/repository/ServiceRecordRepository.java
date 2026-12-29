package org.vvs.valimbavaka.feature.salonservice.repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import jakarta.persistence.LockModeType;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import org.vvs.valimbavaka.feature.salonservice.domain.ServiceRecord;
import org.vvs.valimbavaka.feature.salonservice.dto.SalonConsumptionRDto;
import org.vvs.valimbavaka.shared.operation.OperationRepository;

/** A performed service is a validated operation (JNL-02): saved, read and cancelled, never deleted. */
public interface ServiceRecordRepository extends OperationRepository<ServiceRecord, UUID> {

    /** Next number of the service record sequence (gaps are possible, a number is never reused). */
    @Query(value = "select nextval('service_record_number_seq')", nativeQuery = true)
    long nextNumber();

    Optional<ServiceRecord> findByRequestKey(UUID requestKey);

    /** Service locked in write until the end of the transaction: two cancellations are serialized (SRV-05). */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from ServiceRecord r where r.id = :id")
    Optional<ServiceRecord> findByIdForUpdate(UUID id);

    /** Search on number, service, customer and seller over {@code [from, to[}; empty {@code search} = all. */
    @Query(value = """
            select r from ServiceRecord r
            where r.createdAt >= :from and r.createdAt < :to
              and (lower(r.number) like lower(concat('%', :search, '%'))
                   or lower(r.serviceName) like lower(concat('%', :search, '%'))
                   or lower(coalesce(r.customerName, '')) like lower(concat('%', :search, '%'))
                   or lower(r.sellerName) like lower(concat('%', :search, '%')))
            """, countQuery = """
            select count(r) from ServiceRecord r
            where r.createdAt >= :from and r.createdAt < :to
              and (lower(r.number) like lower(concat('%', :search, '%'))
                   or lower(r.serviceName) like lower(concat('%', :search, '%'))
                   or lower(coalesce(r.customerName, '')) like lower(concat('%', :search, '%'))
                   or lower(r.sellerName) like lower(concat('%', :search, '%')))
            """)
    Page<ServiceRecord> search(String search, Instant from, Instant to, Pageable pageable);

    /** Services recorded by {@code sellerId} in {@code [from, to[} (SRV-03, day history of a seller). */
    @Query(value = """
            select r from ServiceRecord r
            where r.sellerId = :sellerId and r.createdAt >= :from and r.createdAt < :to
            """, countQuery = """
            select count(r) from ServiceRecord r
            where r.sellerId = :sellerId and r.createdAt >= :from and r.createdAt < :to
            """)
    Page<ServiceRecord> findBySellerBetween(UUID sellerId, Instant from, Instant to, Pageable pageable);

    /** Services performed in {@code [from, to[}, oldest first, the cancelled ones left out. */
    @Query("""
            select r from ServiceRecord r
            where r.createdAt >= :from and r.createdAt < :to and r.cancelledAt is null
            order by r.createdAt, r.number
            """)
    List<ServiceRecord> findPerformedBetween(Instant from, Instant to);

    /** Quantity taken out per article by the services performed in {@code [from, to[}, cancelled since or not. */
    @Query("""
            select new org.vvs.valimbavaka.feature.salonservice.dto.SalonConsumptionRDto(
                p.articleId, sum(p.quantity))
            from ServiceRecord r join r.products p
            where r.createdAt >= :from and r.createdAt < :to
            group by p.articleId
            order by p.articleId
            """)
    List<SalonConsumptionRDto> consumptionBetween(Instant from, Instant to);

    /** Quantity put back per article by the cancellations made in {@code [from, to[} (SRV-05). */
    @Query("""
            select new org.vvs.valimbavaka.feature.salonservice.dto.SalonConsumptionRDto(
                p.articleId, sum(p.quantity))
            from ServiceRecord r join r.products p
            where r.cancelledAt >= :from and r.cancelledAt < :to
            group by p.articleId
            order by p.articleId
            """)
    List<SalonConsumptionRDto> restoredBetween(Instant from, Instant to);

    /** Money of the services performed in {@code [from, to[}; cancelled and « non saisi » ones left out (SRV-05). */
    @Query("""
            select new org.vvs.valimbavaka.feature.salonservice.repository.ServicePaymentTotal(
                r.paymentMethod, sum(r.price))
            from ServiceRecord r
            where r.createdAt >= :from and r.createdAt < :to
              and r.cancelledAt is null and r.paymentMethod is not null
            group by r.paymentMethod
            order by r.paymentMethod
            """)
    List<ServicePaymentTotal> paymentTotalsBetween(Instant from, Instant to);
}
