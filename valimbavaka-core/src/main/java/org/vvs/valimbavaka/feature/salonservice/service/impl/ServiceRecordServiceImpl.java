package org.vvs.valimbavaka.feature.salonservice.service.impl;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.AuditorAware;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import org.vvs.valimbavaka.core.exception.NotFoundException;
import org.vvs.valimbavaka.core.exception.UnauthorizedException;
import org.vvs.valimbavaka.feature.commission.domain.CommissionSource;
import org.vvs.valimbavaka.feature.commission.domain.CommissionSourceType;
import org.vvs.valimbavaka.feature.commission.service.CommissionService;
import org.vvs.valimbavaka.feature.day.service.BusinessDayService;
import org.vvs.valimbavaka.feature.journal.domain.JournalAction;
import org.vvs.valimbavaka.feature.journal.service.JournalService;
import org.vvs.valimbavaka.feature.salonservice.domain.ServiceRecord;
import org.vvs.valimbavaka.feature.salonservice.domain.ServiceRecordDraft;
import org.vvs.valimbavaka.feature.salonservice.domain.ServiceRecordProduct;
import org.vvs.valimbavaka.feature.salonservice.dto.SalonConsumptionRDto;
import org.vvs.valimbavaka.feature.salonservice.dto.ServiceRecordRDto;
import org.vvs.valimbavaka.feature.salonservice.dto.ServiceRecordWDto;
import org.vvs.valimbavaka.feature.salonservice.mapper.ServiceRecordMapper;
import org.vvs.valimbavaka.feature.salonservice.repository.ServiceRecordRepository;
import org.vvs.valimbavaka.feature.salonservice.service.ServiceRecordService;
import org.vvs.valimbavaka.feature.stock.service.StockMovementService;
import org.vvs.valimbavaka.shared.dto.PageQuery;
import org.vvs.valimbavaka.shared.dto.PageResponse;
import org.vvs.valimbavaka.shared.dto.SortDirection;
import org.vvs.valimbavaka.shared.text.FrenchNumbers;

@Service
@Transactional(readOnly = true)
public class ServiceRecordServiceImpl implements ServiceRecordService {

    private static final Logger log = LoggerFactory.getLogger(ServiceRecordServiceImpl.class);

    static final String RESOURCE_TYPE = "SERVICE_RECORD";

    /** Bounds of « every day » in the paged list. */
    private static final SalonDay ALWAYS = new SalonDay(Instant.EPOCH, Instant.parse("9999-12-31T00:00:00Z"));

    private static final Set<String> SORT_FIELDS = Set.of("createdAt", "number", "serviceName", "price");

    private final ServiceRecordRepository serviceRecordRepository;
    private final ServiceRecordMapper serviceRecordMapper;
    private final ServiceRecordPolicy policy;
    private final StockMovementService stockMovementService;
    private final JournalService journalService;
    private final AuditorAware<UUID> auditorAware;
    private final Clock clock;
    private final CommissionService commissionService;
    private final BusinessDayService businessDayService;

    ServiceRecordServiceImpl(
            ServiceRecordRepository serviceRecordRepository,
            ServiceRecordMapper serviceRecordMapper,
            ServiceRecordPolicy policy,
            StockMovementService stockMovementService,
            JournalService journalService,
            AuditorAware<UUID> auditorAware,
            Clock clock,
            CommissionService commissionService,
            BusinessDayService businessDayService) {
        this.serviceRecordRepository = serviceRecordRepository;
        this.serviceRecordMapper = serviceRecordMapper;
        this.policy = policy;
        this.stockMovementService = stockMovementService;
        this.journalService = journalService;
        this.auditorAware = auditorAware;
        this.clock = clock;
        this.commissionService = commissionService;
        this.businessDayService = businessDayService;
    }

    @Override
    public PageResponse<ServiceRecordRDto> getServiceRecords(PageQuery query, @Nullable LocalDate date) {
        var period = date == null ? ALWAYS : SalonDay.of(date);
        var pageable = query.toPageable(SORT_FIELDS, "createdAt", SortDirection.DESC);
        return PageResponse.from(serviceRecordRepository
                .search(query.searchTerm(), period.from(), period.to(), pageable)
                .map(serviceRecordMapper::toRDto));
    }

    @Override
    public PageResponse<ServiceRecordRDto> getMyServiceRecords(PageQuery query, @Nullable LocalDate date) {
        var sellerId = auditorAware
                .getCurrentAuditor()
                .orElseThrow(() -> new UnauthorizedException("Une session active est requise."));
        var period = SalonDay.of(date != null ? date : SalonDay.dateOf(clock.instant()));
        var pageable = query.toPageable(SORT_FIELDS, "createdAt", SortDirection.DESC);
        return PageResponse.from(serviceRecordRepository
                .findBySellerBetween(sellerId, period.from(), period.to(), pageable)
                .map(serviceRecordMapper::toRDto));
    }

    @Override
    public ServiceRecordRDto getServiceRecordById(UUID serviceRecordId) {
        return serviceRecordRepository
                .findById(serviceRecordId)
                .map(serviceRecordMapper::toRDto)
                .orElseThrow(() -> new NotFoundException("Prestation introuvable : " + serviceRecordId));
    }

    @Override
    @Transactional
    public ServiceRecordRDto recordService(ServiceRecordWDto request, @Nullable UUID requestKey) {
        var recorded = requestKey == null
                ? null
                : serviceRecordRepository.findByRequestKey(requestKey).orElse(null);
        if (recorded != null) {
            log.info("Prestation {} déjà enregistrée par cette requête : renvoyée telle quelle", recorded.getNumber());
            return serviceRecordMapper.toRDto(recorded);
        }
        // The day is held first: a closing running at the same time waits, or this service is refused
        businessDayService.requireOpenDay();
        var draft = policy.draft(request);
        var number = "PRE-%04d".formatted(serviceRecordRepository.nextNumber());
        var serviceRecord =
                serviceRecordRepository.save(ServiceRecord.record(number, draft).enteredBy(requestKey));
        stockMovementService.recordAll(SalonMovements.consumed(serviceRecord));
        journalService.record(
                JournalAction.CREATE, RESOURCE_TYPE, serviceRecord.getId(), description(serviceRecord, draft));
        creditCommission(serviceRecord);
        log.info("Prestation {} enregistrée", serviceRecord.getId());
        return serviceRecordMapper.toRDto(serviceRecord);
    }

    /** E.g. {@code Prestation PRE-0012 : Manucure (15 000 Ar, Espèces), 1 produit(s) consommé(s) au salon}. */
    private static String description(ServiceRecord serviceRecord, ServiceRecordDraft draft) {
        var text = "Prestation %s : %s (%s, %s), %d produit(s) consommé(s) au salon"
                .formatted(
                        serviceRecord.getNumber(),
                        serviceRecord.getServiceName(),
                        FrenchNumbers.ariary(serviceRecord.getPrice()),
                        draft.paymentMethod().label(),
                        serviceRecord.getProducts().size());
        var above = serviceRecord.getProducts().stream()
                .filter(ServiceRecordProduct::isAboveRecipe)
                .map(ServiceRecordServiceImpl::overuse)
                .collect(Collectors.joining(", "));
        return above.isEmpty() ? text : text + ", au-dessus de la recette : " + above;
    }

    /** E.g. {@code Huile de coco 0,15 au lieu de 0,015}. */
    private static String overuse(ServiceRecordProduct product) {
        return "%s %s au lieu de %s"
                .formatted(product.getArticleName(), plain(product.getQuantity()), plain(product.getRecipeQuantity()));
    }

    private static String plain(@Nullable BigDecimal quantity) {
        return quantity == null ? "0" : FrenchNumbers.number(quantity);
    }

    /**
     * COM-02: commission of the service in the same transaction (rate of the service, otherwise of the store channel,
     * otherwise of the seller; none if the account is not a seller). No purchase cost is frozen on a service record:
     * the rate applies to its price.
     */
    private void creditCommission(ServiceRecord serviceRecord) {
        commissionService.calculate(new CommissionSource(
                CommissionSourceType.SERVICE_RECORD,
                serviceRecord.getId(),
                serviceRecord.getNumber(),
                serviceRecord.getSellerId(),
                serviceRecord.getSalesChannelId(),
                serviceRecord.getSalonServiceId(),
                SalonDay.dateOf(clock.instant()),
                serviceRecord.getPrice(),
                null));
    }

    @Override
    public List<ServiceRecordRDto> getServiceRecordsBetween(Instant from, Instant to) {
        return serviceRecordRepository.findPerformedBetween(from, to).stream()
                .map(serviceRecordMapper::toRDto)
                .toList();
    }

    @Override
    public List<SalonConsumptionRDto> getSalonConsumption(Instant from, Instant to) {
        var quantities = new HashMap<UUID, BigDecimal>();
        for (var consumed : serviceRecordRepository.consumptionBetween(from, to)) {
            quantities.merge(consumed.articleId(), consumed.quantity(), BigDecimal::add);
        }
        for (var restored : serviceRecordRepository.restoredBetween(from, to)) {
            quantities.merge(restored.articleId(), restored.quantity().negate(), BigDecimal::add);
        }
        return quantities.entrySet().stream()
                .filter(entry -> entry.getValue().signum() != 0)
                .map(entry -> new SalonConsumptionRDto(entry.getKey(), entry.getValue()))
                .sorted(Comparator.comparing(SalonConsumptionRDto::articleId))
                .toList();
    }
}
