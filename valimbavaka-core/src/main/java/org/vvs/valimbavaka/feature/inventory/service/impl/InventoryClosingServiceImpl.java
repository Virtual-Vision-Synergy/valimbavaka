package org.vvs.valimbavaka.feature.inventory.service.impl;

import java.math.BigDecimal;
import java.time.Clock;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Predicate;
import java.util.stream.Collectors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import org.vvs.valimbavaka.core.exception.BusinessException;
import org.vvs.valimbavaka.core.exception.ConflictException;
import org.vvs.valimbavaka.core.exception.NotFoundException;
import org.vvs.valimbavaka.feature.inventory.domain.InventoryLine;
import org.vvs.valimbavaka.feature.inventory.domain.InventorySession;
import org.vvs.valimbavaka.feature.inventory.domain.InventoryStatus;
import org.vvs.valimbavaka.feature.inventory.dto.InventorySessionRDto;
import org.vvs.valimbavaka.feature.inventory.repository.InventoryLineRepository;
import org.vvs.valimbavaka.feature.inventory.repository.InventorySessionRepository;
import org.vvs.valimbavaka.feature.inventory.service.InventoryClosingService;
import org.vvs.valimbavaka.feature.inventory.service.InventoryService;
import org.vvs.valimbavaka.feature.journal.domain.JournalAction;
import org.vvs.valimbavaka.feature.journal.service.JournalService;
import org.vvs.valimbavaka.feature.stock.domain.StockMovementCommand;
import org.vvs.valimbavaka.feature.stock.domain.StockMovementType;
import org.vvs.valimbavaka.feature.stock.service.StockMovementService;
import org.vvs.valimbavaka.feature.stock.service.StockService;

@Service
@Transactional(readOnly = true)
public class InventoryClosingServiceImpl implements InventoryClosingService {

    private static final Logger log = LoggerFactory.getLogger(InventoryClosingServiceImpl.class);

    private static final String RESOURCE_TYPE = "INVENTORY_SESSION";
    private static final int LISTED_CODES = 5;

    private final InventorySessionRepository sessionRepository;
    private final InventoryLineRepository lineRepository;
    private final InventoryService inventoryService;
    private final StockService stockService;
    private final StockMovementService stockMovementService;
    private final JournalService journalService;
    private final Clock clock;

    public InventoryClosingServiceImpl(
            InventorySessionRepository sessionRepository,
            InventoryLineRepository lineRepository,
            InventoryService inventoryService,
            StockService stockService,
            StockMovementService stockMovementService,
            JournalService journalService,
            Clock clock) {
        this.sessionRepository = sessionRepository;
        this.lineRepository = lineRepository;
        this.inventoryService = inventoryService;
        this.stockService = stockService;
        this.stockMovementService = stockMovementService;
        this.journalService = journalService;
        this.clock = clock;
    }

    @Override
    @Transactional
    public InventorySessionRDto closeSession(UUID sessionId) {
        var session = sessionInProgress(sessionId);
        var lines = lineRepository.findBySessionIdOrderByArticleCode(sessionId);
        checkReady(lines);
        var adjustments = adjustStock(session, lines);
        session.close(clock.instant());
        sessionRepository.saveAndFlush(session);
        var closed = inventoryService.getSession(sessionId);
        journalService.record(JournalAction.UPDATE, RESOURCE_TYPE, sessionId, describe(closed, adjustments));
        log.info("Session d'inventaire {} clôturée : {} ajustement(s) de stock", sessionId, adjustments);
        return closed;
    }

    @Override
    @Transactional
    public InventorySessionRDto cancelSession(UUID sessionId) {
        var session = sessionInProgress(sessionId);
        session.cancel();
        sessionRepository.saveAndFlush(session);
        var cancelled = inventoryService.getSession(sessionId);
        var label = "Annulation de la session d'inventaire %s · %s : stock inchangé"
                .formatted(cancelled.number(), cancelled.locationLabel());
        journalService.record(JournalAction.UPDATE, RESOURCE_TYPE, sessionId, label);
        log.info("Session d'inventaire {} annulée, stock inchangé", sessionId);
        return cancelled;
    }

    /** Locks the session until the end of the transaction, then checks it is still in progress. */
    private InventorySession sessionInProgress(UUID sessionId) {
        var session = sessionRepository
                .findByIdForUpdate(sessionId)
                .orElseThrow(() -> new NotFoundException("Session d'inventaire introuvable : " + sessionId));
        if (session.getStatus() != InventoryStatus.IN_PROGRESS) {
            throw new ConflictException("La session " + session.getNumber() + " n'est plus en cours.");
        }
        return session;
    }

    /** Every line counted and every gap explained (INV-03), as the counting page already requires. */
    private static void checkReady(List<InventoryLine> lines) {
        var notCounted = codesOf(lines, line -> line.getCountedQuantity() == null);
        if (!notCounted.isEmpty()) {
            throw new BusinessException("Clôture impossible : article(s) non compté(s) " + notCounted + ".");
        }
        var withoutReason = codesOf(lines, line -> line.hasGap() && line.getReason() == null);
        if (!withoutReason.isEmpty()) {
            throw new BusinessException("Clôture impossible : écart(s) sans motif " + withoutReason + ".");
        }
    }

    /** Example: "ART-0031, ART-0032 (2)"; empty when no line matches. */
    private static String codesOf(List<InventoryLine> lines, Predicate<InventoryLine> filter) {
        var codes =
                lines.stream().filter(filter).map(InventoryLine::getArticleCode).toList();
        if (codes.isEmpty()) {
            return "";
        }
        var listed = codes.stream().limit(LISTED_CODES).collect(Collectors.joining(", "));
        return "%s%s (%d)".formatted(listed, codes.size() > LISTED_CODES ? "…" : "", codes.size());
    }

    /**
     * One {@code INVENTORY} movement per gap, for the quantity measured at the count (STK-07): what moved between the
     * count and the closing stays. A gap already settled by a later count (evening closing, JR-08) is left out.
     */
    private int adjustStock(InventorySession session, List<InventoryLine> lines) {
        var locationId = session.getLocationId();
        var gaps = lines.stream().filter(InventoryLine::hasGap).toList();
        var articleIds = gaps.stream().map(InventoryLine::getArticleId).toList();
        var corrections = stockService.getLastCountCorrections(locationId, articleIds);
        var toApply = gaps.stream()
                .filter(line -> !line.isSettledBy(corrections.get(line.getArticleId())))
                .toList();
        checkStockHoldsGaps(toApply, stockService.getQuantities(locationId, articleIds));
        stockMovementService.recordAll(toApply.stream()
                .map(line -> new StockMovementCommand(
                        line.getArticleId(), locationId, StockMovementType.INVENTORY, line.gap(), session.getId()))
                .toList());
        return toApply.size();
    }

    /** More units left since the count than were counted: only a new count can tell the stock. */
    private static void checkStockHoldsGaps(List<InventoryLine> lines, Map<UUID, BigDecimal> stock) {
        var toRecount = codesOf(
                lines,
                line -> stock.getOrDefault(line.getArticleId(), BigDecimal.ZERO)
                                .add(line.gap())
                                .signum()
                        < 0);
        if (!toRecount.isEmpty()) {
            throw new ConflictException(
                    "Clôture impossible : le stock a trop baissé depuis le comptage, recomptez " + toRecount + ".");
        }
    }

    /** Example: "Clôture de la session d'inventaire INV-0012 · Boutique : 12 article(s), 3 ajustement(s) de stock" */
    private static String describe(InventorySessionRDto session, int adjustments) {
        return "Clôture de la session d'inventaire %s · %s : %d article(s), %d ajustement(s) de stock"
                .formatted(session.number(), session.locationLabel(), session.lineCount(), adjustments);
    }
}
