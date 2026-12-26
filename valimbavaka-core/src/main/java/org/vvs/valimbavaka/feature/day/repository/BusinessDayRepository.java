package org.vvs.valimbavaka.feature.day.repository;

import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import org.vvs.valimbavaka.feature.day.domain.BusinessDay;
import org.vvs.valimbavaka.feature.day.domain.DayStatus;
import org.vvs.valimbavaka.shared.operation.OperationRepository;

/** A business day is never deleted (JNL-02): it is closed (JR-06). One day per date (unique constraint). */
public interface BusinessDayRepository extends OperationRepository<BusinessDay, UUID> {

    /** Flushes at once: two simultaneous openings of the same date end in a 409 instead of a late failure. */
    BusinessDay saveAndFlush(BusinessDay day);

    /** Day of the date locked in writing until the end of the transaction: two closings run one after the other. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select d from BusinessDay d where d.businessDate = :date")
    Optional<BusinessDay> findByBusinessDateForUpdate(LocalDate date);

    /**
     * Day of the date locked in reading until the end of the transaction: the sales do not wait for each other, but a
     * closing waits for them and they wait for it (JR-06).
     */
    @Lock(LockModeType.PESSIMISTIC_READ)
    @Query("select d from BusinessDay d where d.businessDate = :date")
    Optional<BusinessDay> findByBusinessDateForShare(LocalDate date);

    boolean existsByBusinessDate(LocalDate businessDate);

    Optional<BusinessDay> findByBusinessDate(LocalDate businessDate);

    /** Oldest day before the given date still in the status: a day nobody closed when it is {@code OPEN}. */
    Optional<BusinessDay> findFirstByStatusAndBusinessDateLessThanOrderByBusinessDateAsc(
            DayStatus status, LocalDate businessDate);

    /**
     * Oldest open day before the given date whose cash no closing has counted since (JR-15): once a later day is
     * closed, its count holds the cash of the days before it.
     */
    @Query("""
            select min(d.businessDate) from BusinessDay d
            where d.status = org.vvs.valimbavaka.feature.day.domain.DayStatus.OPEN and d.businessDate < :date
              and not exists (select c.id from BusinessDay c
                where c.status = org.vvs.valimbavaka.feature.day.domain.DayStatus.CLOSED
                  and c.businessDate > d.businessDate and c.businessDate < :date)
            """)
    Optional<LocalDate> findBlockingDate(LocalDate date);

    /** Last day before the given date in the status: the evening whose cash float starts that date (JR-06). */
    Optional<BusinessDay> findFirstByStatusAndBusinessDateLessThanOrderByBusinessDateDesc(
            DayStatus status, LocalDate businessDate);

    /** Last day opened before the given date (previous working day, JR-02); empty for the very first day. */
    Optional<BusinessDay> findFirstByBusinessDateLessThanOrderByBusinessDateDesc(LocalDate businessDate);
}
