package org.vvs.valimbavaka.feature.commission.repository;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.repository.Repository;

import org.vvs.valimbavaka.feature.commission.domain.CommissionRatePeriod;
import org.vvs.valimbavaka.feature.commission.domain.CommissionRateSource;

/** Dated commission rates (COM-05). No delete exposed: a period is replaced in place. */
public interface CommissionRatePeriodRepository extends Repository<CommissionRatePeriod, UUID> {

    CommissionRatePeriod save(CommissionRatePeriod period);

    /** Period of a target in force on {@code date}: the last one started on or before it. */
    Optional<CommissionRatePeriod> findFirstByOriginAndTargetIdAndEffectiveFromLessThanEqualOrderByEffectiveFromDesc(
            CommissionRateSource origin, UUID targetId, LocalDate date);

    List<CommissionRatePeriod> findByOriginAndTargetIdOrderByEffectiveFrom(CommissionRateSource origin, UUID targetId);

    List<CommissionRatePeriod> findByOriginAndTargetIdInOrderByEffectiveFrom(
            CommissionRateSource origin, Collection<UUID> targetIds);
}
