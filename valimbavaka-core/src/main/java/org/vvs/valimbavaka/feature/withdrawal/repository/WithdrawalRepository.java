package org.vvs.valimbavaka.feature.withdrawal.repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import jakarta.persistence.LockModeType;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import org.vvs.valimbavaka.feature.withdrawal.domain.Withdrawal;
import org.vvs.valimbavaka.feature.withdrawal.domain.WithdrawalFilter;
import org.vvs.valimbavaka.feature.withdrawal.domain.WithdrawalStatus;
import org.vvs.valimbavaka.shared.operation.OperationRepository;

/** A withdrawal is never deleted (JNL-02): no delete method, no {@code JpaRepository}. */
public interface WithdrawalRepository extends OperationRepository<Withdrawal, UUID> {

    /** Next number of the withdrawal sequence (gaps are possible, a number is never reused). */
    @Query(value = "select nextval('withdrawal_number_seq')", nativeQuery = true)
    long nextNumber();

    Optional<Withdrawal> findByRequestKey(UUID requestKey);

    /** Withdrawal locked in write until the end of the transaction: two cancellations are serialized. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select w from Withdrawal w where w.id = :id")
    Optional<Withdrawal> findByIdForUpdate(UUID id);

    /** Withdrawals of the period; the search looks into the number, the person and the reason. */
    @Query("""
            select w from Withdrawal w
            where w.businessDate between :#{#filter.from} and :#{#filter.to}
              and (:#{#filter.status} is null or w.status = :#{#filter.status})
              and (lower(w.number) like lower(concat('%', :search, '%'))
                or lower(w.beneficiary) like lower(concat('%', :search, '%'))
                or lower(coalesce(w.reason, '')) like lower(concat('%', :search, '%')))
            """)
    Page<Withdrawal> search(WithdrawalFilter filter, String search, Pageable pageable);

    /** Cash received by the withdrawals done in the period, by location; a location without one is absent. */
    @Query("""
            select new org.vvs.valimbavaka.feature.withdrawal.repository.WithdrawalTotal(
                w.stockLocationId, count(w), sum(coalesce(w.receivedAmount, w.amount)))
            from Withdrawal w
            where w.businessDate between :from and :to
              and w.status = org.vvs.valimbavaka.feature.withdrawal.domain.WithdrawalStatus.VALIDATED
            group by w.stockLocationId
            """)
    List<WithdrawalTotal> totalsBetween(LocalDate from, LocalDate to);

    /** Cash taken out during the day by the administrator, by location; the prepared withdrawals are left out. */
    @Query("""
            select new org.vvs.valimbavaka.feature.withdrawal.repository.WithdrawalTotal(
                w.stockLocationId, count(w), sum(w.amount))
            from Withdrawal w
            where w.businessDate = :day
              and w.preparedAt is null
              and w.status = org.vvs.valimbavaka.feature.withdrawal.domain.WithdrawalStatus.VALIDATED
            group by w.stockLocationId
            """)
    List<WithdrawalTotal> directTotals(LocalDate day);

    /** Prepared cash put back in the till that day, its own day being closed (DEP-04), by location. */
    @Query("""
            select new org.vvs.valimbavaka.feature.withdrawal.repository.WithdrawalTotal(
                w.stockLocationId, count(w), sum(w.amount))
            from Withdrawal w
            where w.returnedOn = :day
            group by w.stockLocationId
            """)
    List<WithdrawalTotal> returnedTotals(LocalDate day);

    /**
     * Withdrawals prepared by the closing of the day (DEP-04), done since or not: one per location. One cancelled after
     * the lock is kept, its cash had left the till of that day.
     */
    @Query("""
            select w from Withdrawal w
            where w.businessDate = :day
              and w.preparedAt is not null
              and (w.status <> org.vvs.valimbavaka.feature.withdrawal.domain.WithdrawalStatus.CANCELLED
                or w.returnedOn is not null)
            """)
    List<Withdrawal> preparedOn(LocalDate day);

    List<Withdrawal> findByStatus(WithdrawalStatus status);
}
