package org.vvs.valimbavaka.feature.dayclosing.repository;

import java.util.List;
import java.util.UUID;

import org.vvs.valimbavaka.feature.dayclosing.domain.DayClosingCash;
import org.vvs.valimbavaka.shared.operation.OperationRepository;

/** One line per day and location, replaced by a recount and never deleted (JNL-02). */
public interface DayClosingCashRepository extends OperationRepository<DayClosingCash, UUID> {

    <S extends DayClosingCash> List<S> saveAll(Iterable<S> cash);

    List<DayClosingCash> findByBusinessDayId(UUID businessDayId);
}
