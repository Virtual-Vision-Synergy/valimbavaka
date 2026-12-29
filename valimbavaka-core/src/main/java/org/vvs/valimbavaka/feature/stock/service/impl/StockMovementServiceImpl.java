package org.vvs.valimbavaka.feature.stock.service.impl;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import org.vvs.valimbavaka.feature.article.dto.ArticleRDto;
import org.vvs.valimbavaka.feature.journal.domain.JournalAction;
import org.vvs.valimbavaka.feature.journal.domain.JournalEntry.Subject;
import org.vvs.valimbavaka.feature.journal.service.JournalService;
import org.vvs.valimbavaka.feature.stock.domain.StockMovement;
import org.vvs.valimbavaka.feature.stock.domain.StockMovementCommand;
import org.vvs.valimbavaka.feature.stock.domain.StockMovementType;
import org.vvs.valimbavaka.feature.stock.domain.StockPlace;
import org.vvs.valimbavaka.feature.stock.dto.StockBalanceRDto;
import org.vvs.valimbavaka.feature.stock.dto.StockMovementRDto;
import org.vvs.valimbavaka.feature.stock.mapper.StockMovementMapper;
import org.vvs.valimbavaka.feature.stock.repository.StockMovementRepository;
import org.vvs.valimbavaka.feature.stock.service.StockMovementService;
import org.vvs.valimbavaka.shared.dto.PageQuery;
import org.vvs.valimbavaka.shared.dto.PageResponse;
import org.vvs.valimbavaka.shared.text.FrenchNumbers;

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
        return recordAll(List.of(command)).getFirst();
    }

    @Override
    @Transactional
    public List<StockMovementRDto> recordAll(List<StockMovementCommand> commands) {
        if (commands.isEmpty()) {
            return List.of();
        }
        var articles = policy.check(commands);
        var movements = commands.stream()
                .map(StockMovement::of)
                .map(stockMovementRepository::save)
                .toList();
        journalService.recordAll(
                JournalAction.CREATE,
                movements.stream()
                        .map(movement -> trace(movement, articles.get(movement.getArticleId())))
                        .toList());
        return movements.stream().map(stockMovementMapper::toRDto).toList();
    }

    @Override
    @Transactional
    public void lock(Collection<StockPlace> places) {
        policy.lock(places);
    }

    @Override
    public List<StockBalanceRDto> getBalancesOf(UUID referenceId) {
        return stockMovementRepository.balancesByReference(referenceId).stream()
                .map(balance -> new StockBalanceRDto(balance.articleId(), balance.locationId(), balance.quantity()))
                .toList();
    }

    @Override
    public List<StockMovementRDto> getRecentMovements(UUID articleId, int limit) {
        var page = PageRequest.of(0, limit);
        var movements = stockMovementRepository.findByArticleIdOrderByOccurredAtDescIdDesc(articleId, page);
        return movements.stream().map(stockMovementMapper::toRDto).toList();
    }

    private static Subject trace(StockMovement movement, ArticleRDto article) {
        var description = "%s de l'article %s · %s : %s"
                .formatted(
                        label(movement.getType()),
                        article.code(),
                        article.name(),
                        FrenchNumbers.number(movement.getQuantity()));
        return new Subject(RESOURCE_TYPE, movement.getId(), description);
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
