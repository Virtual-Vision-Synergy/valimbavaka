package org.vvs.valimbavaka.feature.delivery.service;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import org.vvs.valimbavaka.feature.delivery.domain.DeliveryStatus;
import org.vvs.valimbavaka.feature.delivery.dto.DeliveryOrderRDto;

/** Day view of the deliveries (JR-03): counts per status and latest activity of one day. */
public interface DeliveryDayService {

    /**
     * Number of orders of the round of {@code date} in every status (zero for a status without order): those scheduled
     * that day, and those of an earlier day still to deliver or finished since that day began (LIV-10).
     */
    Map<DeliveryStatus, Long> countByStatus(LocalDate date);

    /** At most {@code limit} orders of the round counted by {@link #countByStatus}, the most recently updated first. */
    List<DeliveryOrderRDto> getRecentOrders(LocalDate date, int limit);

    /** At most {@code limit} orders of a day before {@code date} still to deliver, the oldest day first. */
    List<DeliveryOrderRDto> getLateOrders(LocalDate date, int limit);
}
