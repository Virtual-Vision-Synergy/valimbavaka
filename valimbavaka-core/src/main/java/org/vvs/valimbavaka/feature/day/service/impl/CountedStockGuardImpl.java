package org.vvs.valimbavaka.feature.day.service.impl;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Collection;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import org.vvs.valimbavaka.core.exception.ConflictException;
import org.vvs.valimbavaka.feature.day.domain.BusinessDay;
import org.vvs.valimbavaka.feature.day.repository.BusinessDayRepository;
import org.vvs.valimbavaka.feature.referential.dto.StockLocationRDto;
import org.vvs.valimbavaka.feature.referential.service.ReferentialService;
import org.vvs.valimbavaka.feature.stock.service.CountedStockGuard;
import org.vvs.valimbavaka.shared.dto.PageQuery;

@Service
@Transactional(readOnly = true)
public class CountedStockGuardImpl implements CountedStockGuard {

    private static final String WAREHOUSE_CODE = "WAREHOUSE";
    private static final PageQuery ALL_LOCATIONS = new PageQuery(1, 100, null, "code", null);
    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final BusinessDayRepository dayRepository;
    private final DayOpeningPolicy policy;
    private final ReferentialService referentialService;

    CountedStockGuardImpl(
            BusinessDayRepository dayRepository, DayOpeningPolicy policy, ReferentialService referentialService) {
        this.dayRepository = dayRepository;
        this.policy = policy;
        this.referentialService = referentialService;
    }

    @Override
    @Transactional
    public void requireStillOpen(Collection<UUID> locationIds, String advice) {
        dayRepository
                .findByBusinessDateForShare(policy.today())
                .filter(day -> !day.isOpen())
                .map(BusinessDay::getBusinessDate)
                .ifPresent(closedOn -> refusePointsOfSale(closedOn, locationIds, advice));
    }

    private void refusePointsOfSale(LocalDate closedOn, Collection<UUID> locationIds, String advice) {
        referentialService.getStockLocations(ALL_LOCATIONS).items().stream()
                .filter(location -> locationIds.contains(location.id()) && !WAREHOUSE_CODE.equals(location.code()))
                .map(StockLocationRDto::label)
                .findFirst()
                .ifPresent(label -> {
                    throw new ConflictException(
                            "La journée du %s est clôturée et le stock de l'emplacement %s est compté : %s."
                                    .formatted(DATE_FORMAT.format(closedOn), label, advice));
                });
    }
}
