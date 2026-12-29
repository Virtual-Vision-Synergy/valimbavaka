package org.vvs.valimbavaka.feature.stock.service.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.entry;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.vvs.valimbavaka.core.exception.BusinessException;
import org.vvs.valimbavaka.core.exception.ConflictException;
import org.vvs.valimbavaka.core.exception.NotFoundException;
import org.vvs.valimbavaka.feature.article.dto.ArticleRDto;
import org.vvs.valimbavaka.feature.article.service.ArticleService;
import org.vvs.valimbavaka.feature.referential.service.ReferentialService;
import org.vvs.valimbavaka.feature.stock.domain.StockMovementCommand;
import org.vvs.valimbavaka.feature.stock.domain.StockMovementType;
import org.vvs.valimbavaka.feature.stock.repository.StockBalance;
import org.vvs.valimbavaka.feature.stock.repository.StockMovementRepository;

@ExtendWith(MockitoExtension.class)
class StockMovementPolicyTest {

    private static final UUID ARTICLE_ID = UUID.randomUUID();
    private static final UUID LOCATION_ID = UUID.randomUUID();

    @Mock
    private ArticleService articleService;

    @Mock
    private ReferentialService referentialService;

    @Mock
    private StockMovementRepository stockMovementRepository;

    private StockMovementPolicy sut;

    @BeforeEach
    void setUp() {
        sut = new StockMovementPolicy(articleService, referentialService, stockMovementRepository);
    }

    @Test
    void check_validMovement_returnsTheArticleAndLocksBeforeReadingTheBalance() {
        // Arrange
        var article = StockTestData.article(ARTICLE_ID, "ART-0031");
        when(articleService.getArticlesByIds(Set.of(ARTICLE_ID))).thenReturn(List.of(article));
        when(referentialService.isActiveStockLocation(LOCATION_ID)).thenReturn(true);

        // Act
        var result = check(command(StockMovementType.RECEIPT, "12"));

        // Assert
        assertThat(result).containsExactly(entry(ARTICLE_ID, article));
        var order = inOrder(stockMovementRepository);
        order.verify(stockMovementRepository).lockInOrder(new String[] {ARTICLE_ID + ":" + LOCATION_ID});
        order.verify(stockMovementRepository).balances(Set.of(ARTICLE_ID));
    }

    @Test
    void check_crossedMovements_locksEveryArticleAndLocationOnceInSortedOrder() {
        // Arrange
        arrangeKnownArticleAndLocation();
        var other = UUID.randomUUID();
        when(referentialService.isActiveStockLocation(other)).thenReturn(true);
        var keys = Stream.of(ARTICLE_ID + ":" + LOCATION_ID, ARTICLE_ID + ":" + other)
                .sorted()
                .toArray(String[]::new);

        // Act
        sut.check(List.of(movement(other, "2"), movement(LOCATION_ID, "2"), movement(other, "-2")));

        // Assert
        verify(stockMovementRepository).lockInOrder(keys);
        verify(stockMovementRepository).balances(Set.of(ARTICLE_ID));
        verify(referentialService).isActiveStockLocation(other);
    }

    @Test
    void check_sameArticleTwice_theSecondMovementSeesWhatTheFirstLeft() {
        // Arrange
        arrangeKnownArticleAndLocation();
        arrangeBalance("5");

        // Act + Assert
        assertThatThrownBy(() -> sut.check(
                        List.of(command(StockMovementType.SALE, "-3"), command(StockMovementType.SALE, "-3"))))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("2 disponible");
        assertThat(sut.check(List.of(command(StockMovementType.RECEIPT, "1"), command(StockMovementType.SALE, "-6"))))
                .hasSize(1);
    }

    @Test
    void check_unknownArticle_throwsNotFound() {
        // Arrange
        when(articleService.getArticlesByIds(Set.of(ARTICLE_ID))).thenReturn(List.of());

        // Act + Assert
        assertThatThrownBy(() -> check(command(StockMovementType.RECEIPT, "1")))
                .isInstanceOf(NotFoundException.class)
                .hasMessageContaining(ARTICLE_ID.toString());
    }

    @Test
    void lock_nothing_asksNoLock() {
        // Act
        sut.lock(List.of());

        // Assert
        verifyNoInteractions(stockMovementRepository);
    }

    @Test
    void check_inactiveLocation_throwsBusinessException() {
        // Arrange
        when(articleService.getArticlesByIds(Set.of(ARTICLE_ID)))
                .thenReturn(List.of(StockTestData.article(ARTICLE_ID, "ART-0031")));
        when(referentialService.isActiveStockLocation(LOCATION_ID)).thenReturn(false);

        // Act + Assert
        assertThatThrownBy(() -> check(command(StockMovementType.RECEIPT, "1")))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("emplacement");
    }

    @Test
    void check_zeroQuantity_throwsBusinessException() {
        // Arrange
        arrangeKnownArticleAndLocation();

        // Act + Assert
        assertThatThrownBy(() -> check(command(StockMovementType.INVENTORY, "0")))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("nulle");
    }

    @Test
    void check_positiveSale_throwsBusinessException() {
        // Arrange
        arrangeKnownArticleAndLocation();

        // Act + Assert
        assertThatThrownBy(() -> check(command(StockMovementType.SALE, "2")))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("SALE");
    }

    @Test
    void check_fourDecimals_throwsBusinessException() {
        // Arrange
        arrangeKnownArticleAndLocation();

        // Act + Assert
        assertThatThrownBy(() -> check(command(StockMovementType.RECEIPT, "0.1234")))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("3 décimales");
    }

    @Test
    void check_threeDecimals_isAccepted() {
        // Arrange
        arrangeKnownArticleAndLocation();

        // Act + Assert
        assertThat(check(command(StockMovementType.RECEIPT, "0.125"))).isNotNull();
    }

    @Test
    void check_withdrawalAboveBalance_throwsConflictNamingTheArticle() {
        // Arrange
        arrangeKnownArticleAndLocation();
        arrangeBalance("3.000");

        // Act + Assert
        assertThatThrownBy(() -> check(command(StockMovementType.SALE, "-4")))
                .isInstanceOf(ConflictException.class)
                .hasMessage("Stock insuffisant à cet emplacement pour ART-0031 · Savon noir 100 g : 3 disponible.");
    }

    @Test
    void check_withdrawalOfTheWholeBalance_isAccepted() {
        // Arrange
        arrangeKnownArticleAndLocation();
        arrangeBalance("3.000");

        // Act + Assert
        assertThat(check(command(StockMovementType.SALE, "-3"))).isNotNull();
    }

    private void arrangeKnownArticleAndLocation() {
        when(articleService.getArticlesByIds(Set.of(ARTICLE_ID)))
                .thenReturn(List.of(StockTestData.article(ARTICLE_ID, "ART-0031")));
        when(referentialService.isActiveStockLocation(LOCATION_ID)).thenReturn(true);
    }

    private void arrangeBalance(String quantity) {
        when(stockMovementRepository.balances(Set.of(ARTICLE_ID)))
                .thenReturn(List.of(new StockBalance(ARTICLE_ID, LOCATION_ID, new BigDecimal(quantity))));
    }

    private Map<UUID, ArticleRDto> check(StockMovementCommand command) {
        return sut.check(List.of(command));
    }

    private static StockMovementCommand movement(UUID locationId, String quantity) {
        return new StockMovementCommand(
                ARTICLE_ID, locationId, StockMovementType.TRANSFER, new BigDecimal(quantity), null);
    }

    private static StockMovementCommand command(StockMovementType type, String quantity) {
        return new StockMovementCommand(ARTICLE_ID, LOCATION_ID, type, new BigDecimal(quantity), null);
    }
}
