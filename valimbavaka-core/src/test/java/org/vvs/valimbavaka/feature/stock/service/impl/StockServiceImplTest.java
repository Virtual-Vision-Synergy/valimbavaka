package org.vvs.valimbavaka.feature.stock.service.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Clock;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.vvs.valimbavaka.feature.article.domain.ArticleFilter;
import org.vvs.valimbavaka.feature.article.dto.ArticleRDto;
import org.vvs.valimbavaka.feature.article.service.ArticleService;
import org.vvs.valimbavaka.feature.referential.dto.StockLocationRDto;
import org.vvs.valimbavaka.feature.referential.service.ReferentialService;
import org.vvs.valimbavaka.feature.stock.dto.StockExportRDto;
import org.vvs.valimbavaka.feature.stock.dto.StockLocationQuantityRDto;
import org.vvs.valimbavaka.feature.stock.dto.StockLocationValueRDto;
import org.vvs.valimbavaka.feature.stock.mapper.StockMapper;
import org.vvs.valimbavaka.feature.stock.repository.StockBalance;
import org.vvs.valimbavaka.feature.stock.repository.StockMovementRepository;
import org.vvs.valimbavaka.feature.supplier.service.SupplierService;
import org.vvs.valimbavaka.shared.dto.PageQuery;
import org.vvs.valimbavaka.shared.dto.PageResponse;
import org.vvs.valimbavaka.shared.dto.SortDirection;

@ExtendWith(MockitoExtension.class)
class StockServiceImplTest {

    private static final UUID ARTICLE_ID = UUID.randomUUID();
    private static final UUID OTHER_ARTICLE_ID = UUID.randomUUID();
    private static final StockLocationRDto WAREHOUSE =
            new StockLocationRDto(UUID.randomUUID(), "WAREHOUSE", "Entrepôt");
    private static final StockLocationRDto STORE = new StockLocationRDto(UUID.randomUUID(), "STORE", "Boutique");
    private static final PageQuery QUERY = new PageQuery(1, 20, null, null, null);

    @Mock
    private SupplierService supplierService;

    @Mock
    private ArticleService articleService;

    @Mock
    private ReferentialService referentialService;

    @Mock
    private StockMovementRepository stockMovementRepository;

    private StockServiceImpl sut;

    @BeforeEach
    void setUp() {
        sut = new StockServiceImpl(
                articleService,
                referentialService,
                stockMovementRepository,
                new StockMapper(),
                supplierService,
                Clock.systemUTC());
    }

    @Test
    void getStocks_articleWithMovements_returnsQuantityPerLocationAndTotal() {
        // Arrange
        var page = new PageResponse<>(List.of(StockTestData.article(ARTICLE_ID, "ART-0031")), 1, 20, 1, 1);
        when(articleService.getArticles(eq(QUERY), any(ArticleFilter.class))).thenReturn(page);
        when(referentialService.getStockLocations(any())).thenReturn(locations());
        when(stockMovementRepository.balances(List.of(ARTICLE_ID)))
                .thenReturn(List.of(
                        new StockBalance(ARTICLE_ID, WAREHOUSE.id(), new BigDecimal("30.000")),
                        new StockBalance(ARTICLE_ID, STORE.id(), new BigDecimal("12.500"))));

        // Act
        var result = sut.getStocks(QUERY);

        // Assert
        var stock = result.items().getFirst();
        assertThat(stock.total()).isEqualByComparingTo("42.5");
        assertThat(stock.locations())
                .extracting(StockLocationQuantityRDto::code)
                .containsExactly("WAREHOUSE", "STORE");
        assertThat(stock.locations().get(0).quantity()).isEqualByComparingTo("30");
        assertThat(stock.locations().get(1).quantity()).isEqualByComparingTo("12.5");
    }

    @Test
    void getStock_locationWithoutMovement_isMarkedAsNeverMovedUnlikeAnEmptiedOne() {
        // Arrange
        when(articleService.getArticleById(ARTICLE_ID)).thenReturn(StockTestData.article(ARTICLE_ID, "ART-0031"));
        when(referentialService.getStockLocations(any())).thenReturn(locations());
        when(stockMovementRepository.balances(List.of(ARTICLE_ID)))
                .thenReturn(List.of(new StockBalance(ARTICLE_ID, WAREHOUSE.id(), new BigDecimal("0.000"))));

        // Act
        var stock = sut.getStock(ARTICLE_ID);

        // Assert
        assertThat(stock.locations())
                .extracting(StockLocationQuantityRDto::moved)
                .containsExactly(true, false);
    }

    @Test
    void getExportableStocks_deactivatedArticleStillInStock_isAskedForAndMarked() {
        // Arrange
        var active = StockTestData.article(ARTICLE_ID, "ART-0031");
        var deactivated = StockTestData.deactivated(OTHER_ARTICLE_ID, "ART-0032");
        var page = new PageResponse<>(List.of(active, deactivated), 1, 20, 2, 1);
        var balance = new StockBalance(OTHER_ARTICLE_ID, STORE.id(), new BigDecimal("3"));
        when(stockMovementRepository.nonZeroBalances()).thenReturn(List.of(balance));
        when(articleService.getActiveArticlesAnd(eq(Set.of(OTHER_ARTICLE_ID)), any()))
                .thenReturn(page);
        when(referentialService.getStockLocations(any())).thenReturn(locations());
        when(stockMovementRepository.balances(List.of(ARTICLE_ID, OTHER_ARTICLE_ID)))
                .thenReturn(List.of(balance));

        // Act
        var result = sut.getExportableStocks(QUERY);

        // Assert
        assertThat(result.items())
                .extracting(StockExportRDto::name)
                .containsExactly("Savon noir 100 g", "Savon noir 100 g (Désactivé)");
        assertThat(result.items().getLast().total()).isEqualByComparingTo("3");
    }

    @Test
    void getExportableStocks_defaultSort_flattensTheLocationsAndLeavesTheValueEmptyWithoutCost() {
        // Arrange
        var byName = new PageQuery(1, 20, null, "name", SortDirection.ASC);
        var page = new PageResponse<>(List.of(StockTestData.article(ARTICLE_ID, "ART-0031")), 1, 20, 1, 1);
        when(articleService.getActiveArticlesAnd(Set.of(), byName)).thenReturn(page);
        when(referentialService.getStockLocations(any())).thenReturn(locations());
        when(stockMovementRepository.balances(List.of(ARTICLE_ID)))
                .thenReturn(List.of(new StockBalance(ARTICLE_ID, STORE.id(), new BigDecimal("12"))));

        // Act
        var result = sut.getExportableStocks(new PageQuery(1, 20, null, null, null));

        // Assert
        var row = result.items().getFirst();
        assertThat(row.unit()).isEqualTo("pièce");
        assertThat(row.store()).isEqualByComparingTo("12");
        assertThat(row.warehouse()).isZero();
        assertThat(row.tradeShow()).isZero();
        assertThat(row.total()).isEqualByComparingTo("12");
        assertThat(row.value()).isNull();
    }

    @Test
    void getStocks_onlyActiveArticlesAreRequested() {
        // Arrange
        var empty = new PageResponse<ArticleRDto>(List.of(), 1, 20, 0, 0);
        when(articleService.getArticles(eq(QUERY), eq(new ArticleFilter(null, null, null, true))))
                .thenReturn(empty);
        when(referentialService.getStockLocations(any())).thenReturn(locations());

        // Act
        var result = sut.getStocks(QUERY);

        // Assert
        assertThat(result.items()).isEmpty();
        assertThat(result.totalCount()).isZero();
    }

    @Test
    void getStocks_emptyPage_doesNotQueryTheBalances() {
        // Arrange
        var empty = new PageResponse<ArticleRDto>(List.of(), 1, 20, 0, 0);
        when(articleService.getArticles(eq(QUERY), any(ArticleFilter.class))).thenReturn(empty);
        when(referentialService.getStockLocations(any())).thenReturn(locations());

        // Act
        sut.getStocks(QUERY);

        // Assert
        verify(stockMovementRepository, never()).balances(any());
    }

    @Test
    void getStock_articleWithoutMovement_returnsZeroInEveryLocation() {
        // Arrange
        when(articleService.getArticleById(ARTICLE_ID)).thenReturn(StockTestData.article(ARTICLE_ID, "ART-0031"));
        when(referentialService.getStockLocations(any())).thenReturn(locations());
        when(stockMovementRepository.balances(List.of(ARTICLE_ID))).thenReturn(List.of());

        // Act
        var stock = sut.getStock(ARTICLE_ID);

        // Assert
        assertThat(stock.total()).isEqualByComparingTo("0");
        assertThat(stock.locations()).hasSize(2);
    }

    @Test
    void getValuation_articlesWithAndWithoutCost_returnsQuantityAndValuePerLocation() {
        // Arrange
        when(stockMovementRepository.nonZeroBalances())
                .thenReturn(List.of(
                        new StockBalance(ARTICLE_ID, WAREHOUSE.id(), new BigDecimal("6.000")),
                        new StockBalance(ARTICLE_ID, STORE.id(), new BigDecimal("4.000")),
                        new StockBalance(OTHER_ARTICLE_ID, STORE.id(), new BigDecimal("2.500"))));
        when(articleService.getCosts(Set.of(ARTICLE_ID, OTHER_ARTICLE_ID)))
                .thenReturn(Map.of(ARTICLE_ID, new BigDecimal("3120.50")));
        when(referentialService.getStockLocations(any())).thenReturn(locations());

        // Act
        var result = sut.getValuation();

        // Assert
        assertThat(result.locations()).extracting(StockLocationValueRDto::code).containsExactly("WAREHOUSE", "STORE");
        var warehouse = result.locations().get(0);
        assertThat(warehouse.quantity()).isEqualByComparingTo("6");
        assertThat(warehouse.value()).isEqualTo(new BigDecimal("18723.00"));
        var store = result.locations().get(1);
        assertThat(store.quantity()).isEqualByComparingTo("6.5");
        assertThat(store.value()).isEqualTo(new BigDecimal("12482.00"));
        assertThat(store.unvaluedQuantity()).isEqualByComparingTo("2.5");
        assertThat(result.quantity()).isEqualByComparingTo("12.5");
        assertThat(result.value()).isEqualByComparingTo("31205.00");
        assertThat(result.unvaluedQuantity()).isEqualByComparingTo("2.5");
    }

    @Test
    void getValuation_fractionalQuantity_roundsTheValueToTwoDecimals() {
        // Arrange
        when(stockMovementRepository.nonZeroBalances())
                .thenReturn(List.of(new StockBalance(ARTICLE_ID, WAREHOUSE.id(), new BigDecimal("0.333"))));
        when(articleService.getCosts(Set.of(ARTICLE_ID))).thenReturn(Map.of(ARTICLE_ID, new BigDecimal("1000.05")));
        when(referentialService.getStockLocations(any())).thenReturn(locations());

        // Act
        var result = sut.getValuation();

        // Assert
        assertThat(result.locations().getFirst().value()).isEqualTo(new BigDecimal("333.02"));
    }

    @Test
    void getValuation_noMovement_returnsEveryLocationAtZeroWithoutReadingTheCosts() {
        // Arrange
        when(stockMovementRepository.nonZeroBalances()).thenReturn(List.of());
        when(referentialService.getStockLocations(any())).thenReturn(locations());

        // Act
        var result = sut.getValuation();

        // Assert
        assertThat(result.locations()).hasSize(2);
        assertThat(result.quantity()).isEqualByComparingTo("0");
        assertThat(result.value()).isEqualByComparingTo("0");
        verify(articleService, never()).getCosts(any());
    }

    @Test
    void getValuation_balanceInAnInactiveLocation_isLeftOut() {
        // Arrange
        var inactiveLocationId = UUID.randomUUID();
        when(stockMovementRepository.nonZeroBalances())
                .thenReturn(List.of(new StockBalance(ARTICLE_ID, inactiveLocationId, new BigDecimal("9"))));
        when(articleService.getCosts(Set.of(ARTICLE_ID))).thenReturn(Map.of(ARTICLE_ID, BigDecimal.TEN));
        when(referentialService.getStockLocations(any())).thenReturn(locations());

        // Act
        var result = sut.getValuation();

        // Assert
        assertThat(result.quantity()).isEqualByComparingTo("0");
        assertThat(result.value()).isEqualByComparingTo("0");
    }

    @Test
    void getQuantities_balancesInSeveralLocations_keepsOnlyTheRequestedLocation() {
        // Arrange
        when(stockMovementRepository.balances(List.of(ARTICLE_ID, OTHER_ARTICLE_ID)))
                .thenReturn(List.of(
                        new StockBalance(ARTICLE_ID, STORE.id(), new BigDecimal("12.000")),
                        new StockBalance(ARTICLE_ID, WAREHOUSE.id(), new BigDecimal("30.000")),
                        new StockBalance(OTHER_ARTICLE_ID, WAREHOUSE.id(), new BigDecimal("4.000"))));

        // Act
        var result = sut.getQuantities(STORE.id(), List.of(ARTICLE_ID, OTHER_ARTICLE_ID));

        // Assert
        assertThat(result).containsOnlyKeys(ARTICLE_ID);
        assertThat(result.get(ARTICLE_ID)).isEqualByComparingTo("12");
    }

    @Test
    void getQuantities_noArticle_returnsEmptyMapWithoutQuery() {
        // Act
        var result = sut.getQuantities(STORE.id(), List.of());

        // Assert
        assertThat(result).isEmpty();
        verify(stockMovementRepository, never()).balances(any());
    }

    private static PageResponse<StockLocationRDto> locations() {
        return new PageResponse<>(List.of(WAREHOUSE, STORE), 1, 100, 2, 1);
    }
}
