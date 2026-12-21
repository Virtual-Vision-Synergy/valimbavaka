package org.vvs.valimbavaka.feature.dayclosing.service.impl;

import java.time.Clock;
import java.time.LocalDate;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import org.vvs.valimbavaka.feature.dayclosing.dto.ClosingChecklistRDto;
import org.vvs.valimbavaka.feature.dayclosing.service.DayClosingChecklistService;
import org.vvs.valimbavaka.feature.delivery.service.DeliveryDayService;
import org.vvs.valimbavaka.feature.shooting.service.ShootingSummaryService;

@Service
@Transactional(readOnly = true)
public class DayClosingChecklistServiceImpl implements DayClosingChecklistService {

    private final DeliveryDayService deliveryDayService;
    private final ShootingSummaryService shootingSummaryService;
    private final Clock clock;

    DayClosingChecklistServiceImpl(
            DeliveryDayService deliveryDayService, ShootingSummaryService shootingSummaryService, Clock clock) {
        this.deliveryDayService = deliveryDayService;
        this.shootingSummaryService = shootingSummaryService;
        this.clock = clock;
    }

    @Override
    public ClosingChecklistRDto getChecklist() {
        var today = LocalDate.now(clock.withZone(DayClosingServiceImpl.BUSINESS_ZONE));
        long done = 0;
        long total = 0;
        for (var entry : deliveryDayService.countByStatus(today).entrySet()) {
            total += entry.getValue();
            if (entry.getKey().isFinal()) {
                done += entry.getValue();
            }
        }
        var lateShootings = shootingSummaryService.getSummary().lateCount();
        return new ClosingChecklistRDto(done, total, lateShootings);
    }
}
