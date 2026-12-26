package org.vvs.valimbavaka.feature.dayclosing.repository;

import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.Query;

import org.vvs.valimbavaka.feature.dayclosing.domain.DayClosingCash;
import org.vvs.valimbavaka.shared.operation.OperationRepository;

/** One line per day and location, replaced by a recount and never deleted (JNL-02). */
public interface DayClosingCashRepository extends OperationRepository<DayClosingCash, UUID> {

    <S extends DayClosingCash> List<S> saveAll(Iterable<S> cash);

    List<DayClosingCash> findByBusinessDayId(UUID businessDayId);

    /**
     * Last count of each till, out of the given day, that put cash aside for the owner (JR-14). An evening without
     * anything to hand over is skipped: what stayed in the till then was not the usual float.
     */
    @Query("""
            select c from DayClosingCash c
            where c.businessDayId <> :businessDayId
              and (c.preparedAmount > 0 or c.toHandOverAmount > 0)
              and c.countedAt = (select max(o.countedAt) from DayClosingCash o
                where o.locationId = c.locationId and o.businessDayId <> :businessDayId
                  and (o.preparedAmount > 0 or o.toHandOverAmount > 0))
            """)
    List<DayClosingCash> findLastWithCashPutAside(UUID businessDayId);
}
