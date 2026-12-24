package org.vvs.valimbavaka.feature.salonservice.service.impl;

import java.time.Clock;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import org.vvs.valimbavaka.core.exception.NotFoundException;
import org.vvs.valimbavaka.feature.commission.domain.CommissionSourceType;
import org.vvs.valimbavaka.feature.commission.service.CommissionService;
import org.vvs.valimbavaka.feature.day.service.BusinessDayService;
import org.vvs.valimbavaka.feature.journal.domain.JournalAction;
import org.vvs.valimbavaka.feature.journal.service.JournalService;
import org.vvs.valimbavaka.feature.salonservice.domain.ServiceRecord;
import org.vvs.valimbavaka.feature.salonservice.dto.ServiceRecordRDto;
import org.vvs.valimbavaka.feature.salonservice.mapper.ServiceRecordMapper;
import org.vvs.valimbavaka.feature.salonservice.repository.ServiceRecordRepository;
import org.vvs.valimbavaka.feature.salonservice.service.ServiceCancellationService;
import org.vvs.valimbavaka.feature.stock.service.StockMovementService;
import org.vvs.valimbavaka.shared.text.FrenchNumbers;

@Service
@Transactional(readOnly = true)
public class ServiceCancellationServiceImpl implements ServiceCancellationService {

    private static final Logger log = LoggerFactory.getLogger(ServiceCancellationServiceImpl.class);

    private final ServiceRecordRepository serviceRecordRepository;
    private final ServiceRecordMapper serviceRecordMapper;
    private final BusinessDayService businessDayService;
    private final StockMovementService stockMovementService;
    private final CommissionService commissionService;
    private final JournalService journalService;
    private final Clock clock;

    ServiceCancellationServiceImpl(
            ServiceRecordRepository serviceRecordRepository,
            ServiceRecordMapper serviceRecordMapper,
            BusinessDayService businessDayService,
            StockMovementService stockMovementService,
            CommissionService commissionService,
            JournalService journalService,
            Clock clock) {
        this.serviceRecordRepository = serviceRecordRepository;
        this.serviceRecordMapper = serviceRecordMapper;
        this.businessDayService = businessDayService;
        this.stockMovementService = stockMovementService;
        this.commissionService = commissionService;
        this.journalService = journalService;
        this.clock = clock;
    }

    @Override
    @Transactional
    public ServiceRecordRDto cancelService(UUID serviceRecordId, String reason) {
        var serviceRecord = serviceRecordRepository
                .findByIdForUpdate(serviceRecordId)
                .orElseThrow(() -> new NotFoundException("Prestation introuvable : " + serviceRecordId));
        // 409 once the day of the service is closed: its expected cash is frozen
        businessDayService.lockOpenDay(SalonDay.dateOf(serviceRecord.getCreatedAt()));
        var motive = reason.strip();
        serviceRecord.cancel(motive, clock.instant());
        stockMovementService.recordAll(SalonMovements.restored(serviceRecord));
        commissionService.cancelBySource(CommissionSourceType.SERVICE_RECORD, serviceRecord.getId());
        journalService.record(
                JournalAction.CANCEL,
                ServiceRecordServiceImpl.RESOURCE_TYPE,
                serviceRecord.getId(),
                description(serviceRecord, motive));
        log.info("Prestation {} annulée", serviceRecord.getId());
        return serviceRecordMapper.toRDto(serviceRecord);
    }

    private static String description(ServiceRecord serviceRecord, String motive) {
        return "Prestation %s annulée (%s) : %s (%s), %d produit(s) remis au salon"
                .formatted(
                        serviceRecord.getNumber(),
                        motive,
                        serviceRecord.getServiceName(),
                        FrenchNumbers.ariary(serviceRecord.getPrice()),
                        serviceRecord.getProducts().size());
    }
}
