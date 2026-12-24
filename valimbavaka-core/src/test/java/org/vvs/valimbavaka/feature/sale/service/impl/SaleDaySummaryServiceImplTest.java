package org.vvs.valimbavaka.feature.sale.service.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.vvs.valimbavaka.feature.article.dto.ArticleRDto;
import org.vvs.valimbavaka.feature.article.service.ArticleService;
import org.vvs.valimbavaka.feature.sale.domain.SaleFilter;
import org.vvs.valimbavaka.feature.sale.dto.SaleDaySellerRDto;
import org.vvs.valimbavaka.feature.sale.dto.SoldArticleRDto;
import org.vvs.valimbavaka.feature.sale.repository.SaleQueryRepository;
import org.vvs.valimbavaka.feature.sale.repository.SoldArticleTotal;
import org.vvs.valimbavaka.feature.user.dto.UserRDto;
import org.vvs.valimbavaka.feature.user.service.UserService;

@ExtendWith(MockitoExtension.class)
class SaleDaySummaryServiceImplTest {

    /** 21:30 UTC on 21 December = 00:30 on 22 December in Madagascar (UTC+3). */
    private static final Clock JUST_AFTER_MIDNIGHT = Clock.fixed(Instant.parse("2026-12-21T21:30:00Z"), ZoneOffset.UTC);

    private static final LocalDate TODAY = LocalDate.of(2026, 12, 22);
    private static final UUID SELLER = UUID.randomUUID();
    private static final UUID SOAP = UUID.randomUUID();
    private static final UUID OIL = UUID.randomUUID();

    @Mock
    private SaleQueryRepository saleQueryRepository;

    @Mock
    private ArticleService articleService;

    @Mock
    private UserService userService;

    private SaleDaySummaryServiceImpl sut;

    @BeforeEach
    void setUp() {
        sut = new SaleDaySummaryServiceImpl(saleQueryRepository, articleService, userService, JUST_AFTER_MIDNIGHT);
    }

    @Test
    void getSummary_twoArticles_putsTheMostSoldFirstAndAddsThemUp() {
        // Arrange
        when(saleQueryRepository.soldArticles(TODAY, null, SELLER))
                .thenReturn(List.of(total(SOAP, "2", "17000"), total(OIL, "5", "50000")));
        var soap = article(SOAP, "Savon coco");
        var oil = article(OIL, "Huile de coco");
        when(articleService.getArticlesByIds(Set.of(SOAP, OIL))).thenReturn(List.of(soap, oil));
        var seller = seller();
        when(saleQueryRepository.sellerIds(TODAY)).thenReturn(List.of(SELLER));
        when(userService.getUserById(SELLER)).thenReturn(seller);

        // Act
        var summary = sut.getSummary(new SaleFilter(null, null, SELLER));

        // Assert
        assertThat(summary.businessDate()).isEqualTo(TODAY);
        assertThat(summary.articles())
                .extracting(SoldArticleRDto::articleName)
                .containsExactly("Huile de coco", "Savon coco");
        assertThat(summary.quantity()).isEqualByComparingTo("7");
        assertThat(summary.amount()).isEqualByComparingTo("67000");
        assertThat(summary.sellers()).containsExactly(new SaleDaySellerRDto(SELLER, "Miora Rakoto"));
    }

    @Test
    void getSummary_nothingSold_isEmptyWithZeroTotals() {
        // Arrange
        var day = LocalDate.of(2026, 12, 1);
        when(saleQueryRepository.soldArticles(day, null, null)).thenReturn(List.of());
        when(articleService.getArticlesByIds(Set.of())).thenReturn(List.of());
        when(saleQueryRepository.sellerIds(day)).thenReturn(List.of());

        // Act
        var summary = sut.getSummary(new SaleFilter(day, null, null));

        // Assert
        assertThat(summary.articles()).isEmpty();
        assertThat(summary.sellers()).isEmpty();
        assertThat(summary.quantity()).isZero();
        assertThat(summary.amount()).isZero();
        assertThat(summary.returnedArticles()).isEmpty();
        assertThat(summary.netAmount()).isZero();
    }

    @Test
    void getSummary_creditNoteOnAnEarlierSale_keepsWhatCameBackApartAndTakesItOffTheNet() {
        // Arrange : 3 savons vendus aujourd'hui, 1 savon et 2 huiles d'un autre jour rendus
        when(saleQueryRepository.soldArticles(TODAY, null, null)).thenReturn(List.of(total(SOAP, "3", "25500")));
        when(saleQueryRepository.returnedArticles(TODAY, null, null))
                .thenReturn(List.of(total(SOAP, "1", "8500"), total(OIL, "2", "24000.50")));
        var soap = article(SOAP, "Savon coco");
        var oil = article(OIL, "Huile de coco");
        when(articleService.getArticlesByIds(Set.of(SOAP, OIL))).thenReturn(List.of(soap, oil));

        // Act
        var summary = sut.getSummary(new SaleFilter(TODAY, null, null));

        // Assert
        assertThat(summary.quantity()).isEqualByComparingTo("3");
        assertThat(summary.amount()).isEqualByComparingTo("25500");
        assertThat(summary.articles()).extracting(SoldArticleRDto::articleName).containsExactly("Savon coco");
        assertThat(summary.returnedArticles())
                .extracting(SoldArticleRDto::articleName)
                .containsExactly("Huile de coco", "Savon coco");
        assertThat(summary.returnedQuantity()).isEqualByComparingTo("3");
        assertThat(summary.returnedAmount()).isEqualByComparingTo("32500.50");
        assertThat(summary.netAmount()).isEqualByComparingTo("-7000.50");
    }

    private static SoldArticleTotal total(UUID articleId, String quantity, String amount) {
        return new SoldArticleTotal(articleId, new BigDecimal(quantity), new BigDecimal(amount));
    }

    private static ArticleRDto article(UUID id, String name) {
        var article = mock(ArticleRDto.class);
        when(article.id()).thenReturn(id);
        when(article.name()).thenReturn(name);
        return article;
    }

    private static UserRDto seller() {
        var user = mock(UserRDto.class);
        when(user.id()).thenReturn(SELLER);
        when(user.firstName()).thenReturn("Miora");
        when(user.lastName()).thenReturn("Rakoto");
        return user;
    }
}
