package org.vvs.valimbavaka.feature.dayclosing.repository;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;

import org.vvs.valimbavaka.feature.dayclosing.domain.ClosingGap;
import org.vvs.valimbavaka.feature.dayclosing.domain.ClosingGapStatus;
import org.vvs.valimbavaka.shared.operation.OperationRepository;

/** Gaps found by the locks (JR-09), never deleted (JNL-02). */
public interface ClosingGapRepository extends OperationRepository<ClosingGap, UUID> {

    <S extends ClosingGap> List<S> saveAll(Iterable<S> gaps);

    /** Every status when {@code status} is null. */
    @Query("""
            select g from ClosingGap g
            where g.businessDate between :from and :to
              and (:status is null or g.status = :status)
            """)
    Page<ClosingGap> search(LocalDate from, LocalDate to, @Nullable ClosingGapStatus status, Pageable pageable);

    /** Gap between the prepared and the received cash of a withdrawal (DEP-04): at most one. */
    Optional<ClosingGap> findByWithdrawalId(UUID withdrawalId);

    List<ClosingGap> findByBusinessDayIdIn(Collection<UUID> businessDayIds);
}
