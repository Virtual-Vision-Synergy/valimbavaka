package org.vvs.valimbavaka.feature.stock.service.impl;

import java.util.List;
import java.util.UUID;

import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import org.vvs.valimbavaka.feature.journal.domain.JournalAction;
import org.vvs.valimbavaka.feature.journal.service.JournalService;
import org.vvs.valimbavaka.feature.stock.domain.StockMovement;
import org.vvs.valimbavaka.feature.stock.domain.StockMovementCommand;
import org.vvs.valimbavaka.feature.stock.domain.StockMovementType;
import org.vvs.valimbavaka.feature.stock.dto.StockMovementRDto;
import org.vvs.valimbavaka.feature.stock.mapper.StockMovementMapper;
import org.vvs.valimbavaka.feature.stock.repository.StockMovementRepository;
import org.vvs.valimbavaka.feature.stock.service.StockMovementService;
import org.vvs.valimbavaka.shared.dto.PageQuery;
import org.vvs.valimbavaka.shared.dto.PageResponse;

@Service
@Transactional(readOnly = true)
public class StockMovementServiceImpl implements StockMovementService {

    static final String RESOURCE_TYPE = "STOCK_MOVEMENT";

    private final StockMovementRepository stockMovementRepository;
    private final StockMovementMapper stockMovementMapper;
    private final JournalService journalService;
    private final StockMovementPolicy policy;

    StockMovementServiceImpl(
            StockMovementRepository stockMovementRepository,
            StockMovementMapper stockMovementMapper,
            JournalService journalService,
            StockMovementPolicy policy) {
        this.stockMovementRepository = stockMovementRepository;
        this.stockMovementMapper = stockMovementMapper;
        this.journalService = journalService;
        this.policy = policy;
    }

    @Override
    @Transactional
    public StockMovementRDto record(StockMovementCommand command) {
        var article = policy.check(command);
        var movement = stockMovementRepository.save(StockMovement.of(command));
        journalService.record(
                JournalAction.CREATE,
                RESOURCE_TYPE,
                movement.getId(),
                "%s de l'article %s · %s : %s"
                        .formatted(
                                label(command.type()),
                                article.code(),
                                article.name(),
                                command.quantity().toPlainString()));
        return stockMovementMapper.toRDto(movement);
    }

    @Override
    @Transactional
    public List<StockMovementRDto> recordAll(List<StockMovementCommand> commands) {
        commands.stream().map(StockMovementPolicy::lockKey).distinct().sorted().forEach(stockMovementRepository::lock);
        return commands.stream().map(this::record).toList();
    }

    @Override
    public List<StockMovementRDto> getRecentMovements(UUID articleId, int limit) {
        var page = PageRequest.of(0, limit);
        var movements = stockMovementRepository.findByArticleIdOrderByOccurredAtDescIdDesc(articleId, page);
        return movements.stream().map(stockMovementMapper::toRDto).toList();
    }

    @Override
    public PageResponse<StockMovementRDto> getMovements(UUID articleId, PageQuery query) {
        var page = PageRequest.of(query.page() - 1, query.size());
        return PageResponse.from(stockMovementRepository
                .findAllByArticleIdOrderByOccurredAtDescIdDesc(articleId, page)
                .map(stockMovementMapper::toRDto));
    }

    /** French label of the movement, as displayed in the operations journal. */
    private static String label(StockMovementType type) {
        return switch (type) {
            case RECEIPT -> "Réception";
            case TRANSFER -> "Transfert";
            case SALE -> "Vente";
            case DELIVERY -> "Livraison";
            case RETURN -> "Retour";
            case TRADE_SHOW -> "Salon ou foire";
            case SHOOTING -> "Shooting";
            case PRODUCTION -> "Production";
            case INVENTORY -> "Ajustement d'inventaire";
        };
    }
}
