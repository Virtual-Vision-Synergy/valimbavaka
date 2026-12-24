package org.vvs.valimbavaka.feature.salonservice.service.impl;

import java.time.LocalDate;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import org.vvs.valimbavaka.core.exception.BusinessException;
import org.vvs.valimbavaka.feature.referential.service.ReferentialService;
import org.vvs.valimbavaka.feature.salonservice.dto.ServicePaymentTotalRDto;
import org.vvs.valimbavaka.feature.salonservice.repository.ServiceRecordRepository;
import org.vvs.valimbavaka.feature.salonservice.service.ServicePaymentService;

@Service
@Transactional(readOnly = true)
public class ServicePaymentServiceImpl implements ServicePaymentService {

    /** The services are paid at the counter: their money is in the till of the shop, not of the salon. */
    static final String TILL_LOCATION_CODE = "STORE";

    private final ServiceRecordRepository serviceRecordRepository;
    private final ReferentialService referentialService;

    ServicePaymentServiceImpl(ServiceRecordRepository serviceRecordRepository, ReferentialService referentialService) {
        this.serviceRecordRepository = serviceRecordRepository;
        this.referentialService = referentialService;
    }

    @Override
    public List<ServicePaymentTotalRDto> getPaymentTotals(LocalDate day) {
        var period = SalonDay.of(day);
        var totals = serviceRecordRepository.paymentTotalsBetween(period.from(), period.to());
        if (totals.isEmpty()) {
            return List.of();
        }
        var till = referentialService
                .findStockLocationId(TILL_LOCATION_CODE)
                .orElseThrow(() -> new BusinessException("L'emplacement de la boutique est introuvable."));
        return totals.stream()
                .map(total -> new ServicePaymentTotalRDto(till, total.paymentMethod(), total.amount()))
                .toList();
    }
}
