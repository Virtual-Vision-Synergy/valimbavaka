package org.vvs.valimbavaka.feature.dayclosing.service.impl;

import java.time.Clock;
import java.time.LocalDate;

import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import org.vvs.valimbavaka.feature.day.service.BusinessDayService;
import org.vvs.valimbavaka.feature.dayclosing.dto.ClosingChecklistRDto;
import org.vvs.valimbavaka.feature.dayclosing.service.DayClosingChecklistService;
import org.vvs.valimbavaka.feature.delivery.service.DeliveryDayService;
import org.vvs.valimbavaka.feature.shooting.service.ShootingSummaryService;

@Service
@Transactional(readOnly = true)
public class DayClosingChecklistServiceImpl implements DayClosingChecklistService {

    private final BusinessDayService businessDayService;
    private final DeliveryDayService deliveryDayService;
    private final ShootingSummaryService shootingSummaryService;
    private final Clock clock;

    DayClosingChecklistServiceImpl(
            BusinessDayService businessDayService,
            DeliveryDayService deliveryDayService,
            ShootingSummaryService shootingSummaryService,
            Clock clock) {
        this.businessDayService = businessDayService;
        this.deliveryDayService = deliveryDayService;
        this.shootingSummaryService = shootingSummaryService;
        this.clock = clock;
    }

    @Override
    public ClosingChecklistRDto getChecklist(@Nullable LocalDate date) {
        var day = date == null ? LocalDate.now(clock.withZone(DayClosingServiceImpl.BUSINESS_ZONE)) : date;
        long done = 0;
        long total = 0;
        for (var entry : deliveryDayService.countByStatus(day).entrySet()) {
            total += entry.getValue();
            if (entry.getKey().isFinal()) {
                done += entry.getValue();
            }
        }
        var lateShootings = shootingSummaryService.getSummary().lateCount();
        return new ClosingChecklistRDto(
                done,
                total,
                lateShootings,
                businessDayService.findForgottenDate(),
                businessDayService.findBlockingDate(day));
    }
}
