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
import org.vvs.valimbavaka.feature.stock.domain.StockPlace;
import org.vvs.valimbavaka.feature.stock.dto.StockMovementRDto;
import org.vvs.valimbavaka.feature.stock.mapper.StockMovementMapper;
import org.vvs.valimbavaka.feature.stock.repository.StockMovementRepository;
import org.vvs.valimbavaka.feature.stock.service.StockMovementService;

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
    public List<StockMovementRDto> getRecentMovements(UUID articleId, int limit) {
        var page = PageRequest.of(0, limit);
        var movements = stockMovementRepository.findByArticleIdOrderByOccurredAtDescIdDesc(articleId, page);
        return movements.stream().map(stockMovementMapper::toRDto).toList();
    }

    private static Subject trace(StockMovement movement, ArticleRDto article) {
        var description = "Mouvement %s de l'article %s · %s : %s"
                .formatted(
                        movement.getType(),
                        article.code(),
                        article.name(),
                        movement.getQuantity().toPlainString());
        return new Subject(RESOURCE_TYPE, movement.getId(), description);
    }
}
