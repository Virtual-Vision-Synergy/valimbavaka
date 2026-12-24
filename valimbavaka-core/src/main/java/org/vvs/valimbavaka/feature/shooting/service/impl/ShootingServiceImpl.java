package org.vvs.valimbavaka.feature.shooting.service.impl;

import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import org.vvs.valimbavaka.core.exception.NotFoundException;
import org.vvs.valimbavaka.feature.journal.domain.JournalAction;
import org.vvs.valimbavaka.feature.journal.service.JournalService;
import org.vvs.valimbavaka.feature.shooting.domain.Shooting;
import org.vvs.valimbavaka.feature.shooting.domain.ShootingStatus;
import org.vvs.valimbavaka.feature.shooting.dto.ShootingRDto;
import org.vvs.valimbavaka.feature.shooting.dto.ShootingReturnWDto;
import org.vvs.valimbavaka.feature.shooting.dto.ShootingWDto;
import org.vvs.valimbavaka.feature.shooting.mapper.ShootingMapper;
import org.vvs.valimbavaka.feature.shooting.repository.ShootingRepository;
import org.vvs.valimbavaka.feature.shooting.service.ShootingService;
import org.vvs.valimbavaka.feature.stock.domain.StockMovementCommand;
import org.vvs.valimbavaka.feature.stock.domain.StockMovementType;
import org.vvs.valimbavaka.feature.stock.service.CountedStockGuard;
import org.vvs.valimbavaka.feature.stock.service.StockMovementService;
import org.vvs.valimbavaka.shared.dto.PageQuery;
import org.vvs.valimbavaka.shared.dto.PageResponse;
import org.vvs.valimbavaka.shared.dto.SortDirection;

@Service
@Transactional(readOnly = true)
public class ShootingServiceImpl implements ShootingService {

    private static final Logger log = LoggerFactory.getLogger(ShootingServiceImpl.class);

    static final String RESOURCE_TYPE = "SHOOTING";

    /** Heure de la boutique dans le journal (JNL-04), pas l'instant UTC. */
    private static final DateTimeFormatter RETURN_FORMAT =
            DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm").withZone(ZoneId.of("Indian/Antananarivo"));

    private static final Set<String> SORT_FIELDS = Set.of("createdAt", "number", "expectedReturnAt", "status");

    private final ShootingRepository shootingRepository;
    private final ShootingMapper shootingMapper;
    private final ShootingPolicy policy;
    private final StockMovementService stockMovementService;
    private final CountedStockGuard countedStockGuard;
    private final JournalService journalService;

    ShootingServiceImpl(
            ShootingRepository shootingRepository,
            ShootingMapper shootingMapper,
            ShootingPolicy policy,
            StockMovementService stockMovementService,
            CountedStockGuard countedStockGuard,
            JournalService journalService) {
        this.shootingRepository = shootingRepository;
        this.shootingMapper = shootingMapper;
        this.policy = policy;
        this.stockMovementService = stockMovementService;
        this.countedStockGuard = countedStockGuard;
        this.journalService = journalService;
    }

    @Override
    public PageResponse<ShootingRDto> getShootings(PageQuery query, @Nullable ShootingStatus status) {
        var pageable = query.toPageable(SORT_FIELDS, "createdAt", SortDirection.DESC);
        return PageResponse.from(
                shootingRepository.search(query.searchTerm(), status, pageable).map(this::toRDto));
    }

    @Override
    public ShootingRDto getShootingById(UUID shootingId) {
        var shooting = shootingRepository.findById(shootingId).orElseThrow(() -> notFound(shootingId));
        return toRDto(shooting);
    }

    @Override
    @Transactional
    public ShootingRDto createShooting(ShootingWDto request) {
        var draft = policy.draft(request);
        countedStockGuard.requireStillOpen(List.of(request.locationId()), "enregistrez cette sortie demain");
        var number = "SHO-%04d".formatted(shootingRepository.nextNumber());
        var shooting = shootingRepository.save(Shooting.open(number, draft));
        var movements = shooting.getItems().stream()
                .map(item -> new StockMovementCommand(
                        item.getArticleId(),
                        shooting.getLocationId(),
                        StockMovementType.SHOOTING,
                        item.getQuantity().negate(),
                        shooting.getId()))
                .toList();
        stockMovementService.recordAll(movements);
        journalService.record(
                JournalAction.CREATE,
                RESOURCE_TYPE,
                shooting.getId(),
                "Sortie shooting %s : %d article(s), retour prévu le %s"
                        .formatted(
                                number,
                                shooting.getItems().size(),
                                RETURN_FORMAT.format(shooting.getExpectedReturnAt())));
        log.info("Sortie shooting {} enregistrée", shooting.getId());
        return toRDto(shooting);
    }

    @Override
    @Transactional
    public ShootingRDto returnShooting(UUID shootingId, @Nullable ShootingReturnWDto request) {
        var shooting = shootingRepository.findByIdForUpdate(shootingId).orElseThrow(() -> notFound(shootingId));
        var settlements = policy.settlements(shooting, request);
        shooting.settle(settlements);
        if (shooting.isSettled()) {
            policy.markReturned(shooting);
        }
        var movements = settlements.stream()
                .filter(settlement -> settlement.returned().signum() > 0)
                .map(settlement -> new StockMovementCommand(
                        settlement.articleId(),
                        shooting.getLocationId(),
                        StockMovementType.RETURN,
                        settlement.returned(),
                        shooting.getId()))
                .toList();
        stockMovementService.recordAll(movements);
        journalService.record(
                JournalAction.UPDATE, RESOURCE_TYPE, shooting.getId(), ShootingReturnText.of(shooting, settlements));
        log.info("Retour de la sortie shooting {} enregistré", shooting.getId());
        return toRDto(shooting);
    }

    private static NotFoundException notFound(UUID shootingId) {
        return new NotFoundException("Sortie shooting introuvable : " + shootingId);
    }

    private ShootingRDto toRDto(Shooting shooting) {
        return shootingMapper.toRDto(shooting, policy.isLate(shooting));
    }
}
