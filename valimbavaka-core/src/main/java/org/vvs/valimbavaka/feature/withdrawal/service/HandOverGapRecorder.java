package org.vvs.valimbavaka.feature.withdrawal.service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

/** Port of the gaps to review (JR-09), implemented by the closing: prepared cash and received cash differ (DEP-04). */
public interface HandOverGapRecorder {

    /** Called in the transaction of the confirmation, only when the amounts differ. */
    void record(HandOverGap gap);

    /** @param preparedBy account that prepared the cash, {@code null} when it is unknown */
    record HandOverGap(
            UUID withdrawalId,
            String number,
            LocalDate businessDate,
            UUID stockLocationId,
            BigDecimal prepared,
            BigDecimal received,
            @Nullable UUID preparedBy) {}
}
