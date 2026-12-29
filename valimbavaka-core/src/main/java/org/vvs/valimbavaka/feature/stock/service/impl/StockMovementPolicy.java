package org.vvs.valimbavaka.feature.stock.service.impl;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Component;

import org.vvs.valimbavaka.core.exception.BusinessException;
import org.vvs.valimbavaka.core.exception.ConflictException;
import org.vvs.valimbavaka.core.exception.NotFoundException;
import org.vvs.valimbavaka.feature.article.dto.ArticleRDto;
import org.vvs.valimbavaka.feature.article.service.ArticleService;
import org.vvs.valimbavaka.feature.referential.service.ReferentialService;
import org.vvs.valimbavaka.feature.stock.domain.StockMovementCommand;
import org.vvs.valimbavaka.feature.stock.domain.StockPlace;
import org.vvs.valimbavaka.feature.stock.repository.StockMovementRepository;
import org.vvs.valimbavaka.shared.text.FrenchNumbers;

/** Business rules of a movement: known article and location, quantity fitting the type, no negative stock. */
@Component
class StockMovementPolicy {

    private static final int QUANTITY_SCALE = 3;

    private final ArticleService articleService;
    private final ReferentialService referentialService;
    private final StockMovementRepository stockMovementRepository;

    StockMovementPolicy(
            ArticleService articleService,
            ReferentialService referentialService,
            StockMovementRepository stockMovementRepository) {
        this.articleService = articleService;
        this.referentialService = referentialService;
        this.stockMovementRepository = stockMovementRepository;
    }

    /** Takes the locks one after the other, always in the same order: two operations never wait for each other. */
    void lock(Collection<StockPlace> places) {
        var keys = places.stream().map(StockPlace::lockKey).distinct().sorted().toArray(String[]::new);
        if (keys.length > 0) {
            stockMovementRepository.lockInOrder(keys);
        }
    }

    /**
     * Takes the locks until the end of the transaction, then checks the movements in order: each one sees the balance
     * left by those before it. Articles, locations and balances are read once for all of them.
     *
     * @return the sheet of every article moved, by id
     */
    Map<UUID, ArticleRDto> check(List<StockMovementCommand> commands) {
        lock(commands.stream().map(StockMovementCommand::place).toList());
        var articleIds = commands.stream().map(StockMovementCommand::articleId).collect(Collectors.toSet());
        var articles = articleService.getArticlesByIds(articleIds).stream()
                .collect(Collectors.toMap(ArticleRDto::id, Function.identity()));
        var balances = balances(articles.keySet());
        var locations = new HashMap<UUID, Boolean>();
        for (var command : commands) {
            if (!articles.containsKey(command.articleId())) {
                throw new NotFoundException("Article introuvable : " + command.articleId());
            }
            if (!locations.computeIfAbsent(command.locationId(), referentialService::isActiveStockLocation)) {
                throw new BusinessException("L'emplacement de stock est inconnu ou inactif.");
            }
            checkQuantity(command);
            move(balances, command, articles.get(command.articleId()));
        }
        return articles;
    }

    private Map<StockPlace, BigDecimal> balances(Set<UUID> articleIds) {
        var balances = new HashMap<StockPlace, BigDecimal>();
        if (!articleIds.isEmpty()) {
            for (var row : stockMovementRepository.balances(articleIds)) {
                balances.put(new StockPlace(row.articleId(), row.locationId()), row.quantity());
            }
        }
        return balances;
    }

    private static void checkQuantity(StockMovementCommand command) {
        var quantity = command.quantity();
        if (!command.type().accepts(quantity)) {
            throw new BusinessException("La quantité d'un mouvement %s ne peut pas être %s."
                    .formatted(command.type(), quantity.signum() == 0 ? "nulle" : "de ce signe"));
        }
        if (quantity.stripTrailingZeros().scale() > QUANTITY_SCALE) {
            throw new BusinessException("La quantité accepte 3 décimales au maximum.");
        }
    }

    private static void move(Map<StockPlace, BigDecimal> balances, StockMovementCommand command, ArticleRDto article) {
        var balance = balances.getOrDefault(command.place(), BigDecimal.ZERO);
        var left = balance.add(command.quantity());
        if (left.signum() < 0) {
            throw new ConflictException("Stock insuffisant à cet emplacement pour %s · %s : %s disponible."
                    .formatted(article.code(), article.name(), FrenchNumbers.number(balance)));
        }
        balances.put(command.place(), left);
    }
}
