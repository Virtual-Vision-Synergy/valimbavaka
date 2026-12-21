package org.vvs.valimbavaka.feature.report.service.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.vvs.valimbavaka.feature.report.domain.ReportFilter;
import org.vvs.valimbavaka.feature.report.domain.ReportGranularity;
import org.vvs.valimbavaka.feature.report.domain.ReportPeriod;
import org.vvs.valimbavaka.feature.report.dto.ReportRangeRDto;
import org.vvs.valimbavaka.feature.report.dto.ReportRankedArticleRDto;
import org.vvs.valimbavaka.feature.report.dto.ReportSellerRDto;
import org.vvs.valimbavaka.feature.report.repository.ArticleSales;
import org.vvs.valimbavaka.feature.report.repository.DailyRevenue;
import org.vvs.valimbavaka.feature.report.repository.RangeRevenue;
import org.vvs.valimbavaka.feature.report.repository.ReportSaleRepository;
import org.vvs.valimbavaka.feature.report.repository.SalesTotal;
import org.vvs.valimbavaka.feature.report.repository.SellerSales;

@ExtendWith(MockitoExtension.class)
class ReportSalesServiceImplTest {

    private static final ReportPeriod NOVEMBER =
            ReportPeriod.containing(ReportGranularity.MONTH, LocalDate.of(2026, 11, 11));
    private static final LocalDate FIRST = LocalDate.of(2026, 11, 1);
    private static final LocalDate LAST = LocalDate.of(2026, 11, 30);
    private static final UUID STORE = UUID.randomUUID();
    private static final UUID BOTANIKA = UUID.randomUUID();

    @Mock
    private ReportSaleRepository reportSaleRepository;

    private ReportSalesServiceImpl sut;

    @BeforeEach
    void setUp() {
        sut = new ReportSalesServiceImpl(reportSaleRepository);
    }

    @Test
    void getSales_withoutRange_readsTheTotalsOfValidatedSalesOfThePeriod() {
        // Arrange
        when(reportSaleRepository.totals(FIRST, LAST, STORE)).thenReturn(new SalesTotal(new BigDecimal("30000.00"), 3));

        // Act
        var result = sut.getSales(new ReportFilter(NOVEMBER, STORE, null));

        // Assert
        assertThat(result.revenue()).isEqualByComparingTo("30000");
        assertThat(result.salesCount()).isEqualTo(3);
        assertThat(result.averageBasket()).isEqualByComparingTo("10000");
        verify(reportSaleRepository).totals(FIRST, LAST, STORE);
        verifyNoMoreInteractions(reportSaleRepository);
    }

    @Test
    void getSales_withRange_readsTheTotalsOfThatRange() {
        // Arrange
        when(reportSaleRepository.totalsByRange(FIRST, LAST, null, BOTANIKA))
                .thenReturn(new SalesTotal(new BigDecimal("17000.00"), 2));

        // Act
        var result = sut.getSales(new ReportFilter(NOVEMBER, null, BOTANIKA));

        // Assert
        assertThat(result.revenue()).isEqualByComparingTo("17000");
        assertThat(result.salesCount()).isEqualTo(2);
        verifyNoMoreInteractions(reportSaleRepository);
    }

    @Test
    void getSales_noSale_returnsZerosWithoutDividingByZero() {
        // Arrange
        when(reportSaleRepository.totals(FIRST, LAST, null)).thenReturn(new SalesTotal(null, 0));

        // Act
        var result = sut.getSales(new ReportFilter(NOVEMBER, null, null));

        // Assert
        assertThat(result.revenue()).isEqualByComparingTo("0");
        assertThat(result.salesCount()).isZero();
        assertThat(result.averageBasket()).isEqualByComparingTo("0");
    }

    @Test
    void getSales_basketNotRound_isRoundedToTheCent() {
        // Arrange
        when(reportSaleRepository.totals(FIRST, LAST, null)).thenReturn(new SalesTotal(new BigDecimal("10000.00"), 3));

        // Act
        var result = sut.getSales(new ReportFilter(NOVEMBER, null, null));

        // Assert
        assertThat(result.averageBasket()).isEqualByComparingTo("3333.33");
    }

    @Test
    void getTrend_month_hasOnePointPerDayAndZeroForDaysWithoutSale() {
        // Arrange
        var day3 = LocalDate.of(2026, 11, 3);
        var day20 = LocalDate.of(2026, 11, 20);
        when(reportSaleRepository.dailySales(FIRST, LAST, STORE, null))
                .thenReturn(List.of(
                        new DailyRevenue(day3, new BigDecimal("8500.00")),
                        new DailyRevenue(day20, new BigDecimal("17000.00"))));

        // Act
        var result = sut.getTrend(new ReportFilter(NOVEMBER, STORE, null));

        // Assert
        assertThat(result).hasSize(30);
        assertThat(result.get(0).date()).isEqualTo(FIRST);
        assertThat(result.get(0).revenue()).isEqualByComparingTo("0");
        assertThat(result.get(2).date()).isEqualTo(day3);
        assertThat(result.get(2).revenue()).isEqualByComparingTo("8500");
        assertThat(result.get(19).revenue()).isEqualByComparingTo("17000");
        assertThat(result.get(29).date()).isEqualTo(LAST);
    }

    @Test
    void getTrend_year_sumsTheDaysOfEachMonthIntoOnePoint() {
        // Arrange
        var year = ReportPeriod.containing(ReportGranularity.YEAR, LocalDate.of(2026, 6, 1));
        when(reportSaleRepository.dailySales(LocalDate.of(2026, 1, 1), LocalDate.of(2026, 12, 31), null, null))
                .thenReturn(List.of(
                        new DailyRevenue(LocalDate.of(2026, 3, 2), new BigDecimal("1000.00")),
                        new DailyRevenue(LocalDate.of(2026, 3, 30), new BigDecimal("2500.50")),
                        new DailyRevenue(LocalDate.of(2026, 12, 31), new BigDecimal("700.00"))));

        // Act
        var result = sut.getTrend(new ReportFilter(year, null, null));

        // Assert
        assertThat(result).hasSize(12);
        assertThat(result.get(2).date()).isEqualTo(LocalDate.of(2026, 3, 1));
        assertThat(result.get(2).revenue()).isEqualByComparingTo("3500.50");
        assertThat(result.get(11).revenue()).isEqualByComparingTo("700");
        assertThat(result.get(0).revenue()).isEqualByComparingTo("0");
    }

    @Test
    void getTrend_day_isASinglePoint() {
        // Arrange
        var day = ReportPeriod.containing(ReportGranularity.DAY, LocalDate.of(2026, 11, 11));
        when(reportSaleRepository.dailySales(day.from(), day.to(), null, null)).thenReturn(List.of());

        // Act
        var result = sut.getTrend(new ReportFilter(day, null, null));

        // Assert
        assertThat(result).hasSize(1);
        assertThat(result.get(0).revenue()).isEqualByComparingTo("0");
    }

    @Test
    void getTrend_withRange_readsTheDailyRevenueOfThatRange() {
        // Arrange
        when(reportSaleRepository.dailySales(FIRST, LAST, STORE, BOTANIKA))
                .thenReturn(List.of(new DailyRevenue(FIRST, new BigDecimal("4250.00"))));

        // Act
        var result = sut.getTrend(new ReportFilter(NOVEMBER, STORE, BOTANIKA));

        // Assert
        assertThat(result.get(0).revenue()).isEqualByComparingTo("4250");
        verify(reportSaleRepository).dailySales(FIRST, LAST, STORE, BOTANIKA);
        verify(reportSaleRepository).dailyReversals(FIRST, LAST, STORE, BOTANIKA);
        verifyNoMoreInteractions(reportSaleRepository);
    }

    @Test
    void getRanges_twoRanges_givesRevenueAndSharesThatAddUpTo100() {
        // Arrange
        var botanika = new RangeRevenue(BOTANIKA, "BOTANIKA", "Botanika", new BigDecimal("17000.00"));
        var zezika = new RangeRevenue(UUID.randomUUID(), "ZEZIKA", "Zezika", new BigDecimal("8500.00"));
        when(reportSaleRepository.revenueByRange(FIRST, LAST, STORE)).thenReturn(List.of(botanika, zezika));

        // Act
        var result = sut.getRanges(new ReportFilter(NOVEMBER, STORE, null));

        // Assert
        assertThat(result.revenue()).isEqualByComparingTo("25500");
        assertThat(result.items()).extracting(ReportRangeRDto::code).containsExactly("BOTANIKA", "ZEZIKA");
        assertThat(result.items().get(0).share()).isEqualByComparingTo("66.7");
        assertThat(result.items().get(1).share()).isEqualByComparingTo("33.3");
        verify(reportSaleRepository).revenueByRange(FIRST, LAST, STORE);
        verifyNoMoreInteractions(reportSaleRepository);
    }

    @Test
    void getRanges_rangeFilterIsIgnored_readsEveryRangeInOneQuery() {
        // Arrange
        var botanika = new RangeRevenue(BOTANIKA, "BOTANIKA", "Botanika", new BigDecimal("500.00"));
        when(reportSaleRepository.revenueByRange(FIRST, LAST, null)).thenReturn(List.of(botanika));

        // Act
        var result = sut.getRanges(new ReportFilter(NOVEMBER, null, UUID.randomUUID()));

        // Assert
        assertThat(result.items()).hasSize(1);
        assertThat(result.items().getFirst().share()).isEqualByComparingTo("100.0");
        verify(reportSaleRepository).revenueByRange(FIRST, LAST, null);
        verifyNoMoreInteractions(reportSaleRepository);
    }

    @Test
    void getRanges_noSale_isEmptyWithZeroRevenue() {
        // Arrange
        when(reportSaleRepository.revenueByRange(FIRST, LAST, null)).thenReturn(List.of());

        // Act
        var result = sut.getRanges(new ReportFilter(NOVEMBER, null, null));

        // Assert
        assertThat(result.items()).isEmpty();
        assertThat(result.revenue()).isEqualByComparingTo("0");
    }

    @Test
    void getRanges_rangesWithoutRevenue_haveZeroShares() {
        // Arrange
        var botanika = new RangeRevenue(BOTANIKA, "BOTANIKA", "Botanika", BigDecimal.ZERO);
        when(reportSaleRepository.revenueByRange(FIRST, LAST, null)).thenReturn(List.of(botanika));

        // Act
        var result = sut.getRanges(new ReportFilter(NOVEMBER, null, null));

        // Assert
        assertThat(result.items().getFirst().share()).isEqualByComparingTo("0.0");
        assertThat(result.revenue()).isEqualByComparingTo("0");
    }

    @Test
    void getRanking_twoArticles_givesQuantityRevenueMarginAndShareOfAllTheLines() {
        // Arrange
        var soap = sales("SAV-1", "3", "9000.00", "3000.00");
        var oil = sales("HUI-1", "1.5", "4000.00", "1000.50");
        when(reportSaleRepository.topArticles(FIRST, LAST, STORE, BOTANIKA)).thenReturn(List.of(soap, oil));
        when(reportSaleRepository.revenueByArticle(FIRST, LAST, STORE, BOTANIKA))
                .thenReturn(List.of(new BigDecimal("9000.00"), new BigDecimal("4000.00"), new BigDecimal("3000.00")));

        // Act
        var result = sut.getRanking(new ReportFilter(NOVEMBER, STORE, BOTANIKA));

        // Assert: the shares are against the 16000 of all the lines, not against the two rows (13000)
        assertThat(result.size()).isEqualTo(ReportSaleRepository.RANKING_SIZE);
        assertThat(result.revenue()).isEqualByComparingTo("16000");
        assertThat(result.items()).extracting(ReportRankedArticleRDto::code).containsExactly("SAV-1", "HUI-1");
        assertThat(result.items().get(0).quantity()).isEqualByComparingTo("3.000");
        assertThat(result.items().get(0).margin()).isEqualByComparingTo("6000");
        assertThat(result.items().get(0).share()).isEqualByComparingTo("56.3");
        assertThat(result.items().get(1).quantity()).isEqualByComparingTo("1.500");
        assertThat(result.items().get(1).margin()).isEqualByComparingTo("2999.50");
        assertThat(result.items().get(1).share()).isEqualByComparingTo("25.0");
    }

    @Test
    void getRanking_unknownCostOnALine_hasNoMargin() {
        // Arrange
        var soap = new ArticleSales(
                UUID.randomUUID(),
                "SAV-1",
                "Savon",
                new BigDecimal("3"),
                new BigDecimal("9000.00"),
                new BigDecimal("3000.00"),
                2,
                1);
        when(reportSaleRepository.topArticles(FIRST, LAST, null, null)).thenReturn(List.of(soap));
        when(reportSaleRepository.revenueByArticle(FIRST, LAST, null, null))
                .thenReturn(List.of(new BigDecimal("9000.00")));

        // Act
        var result = sut.getRanking(new ReportFilter(NOVEMBER, null, null));

        // Assert
        assertThat(result.items().getFirst().margin()).isNull();
        assertThat(result.items().getFirst().share()).isEqualByComparingTo("100.0");
    }

    @Test
    void getRanking_noSale_isEmptyWithZeroRevenue() {
        // Arrange
        when(reportSaleRepository.topArticles(FIRST, LAST, null, null)).thenReturn(List.of());

        // Act
        var result = sut.getRanking(new ReportFilter(NOVEMBER, null, null));

        // Assert
        assertThat(result.items()).isEmpty();
        assertThat(result.revenue()).isEqualByComparingTo("0");
    }

    @Test
    void getRanking_zeroRevenueArticle_hasZeroShareWithoutDividingByZero() {
        // Arrange
        var gift = sales("GIF-1", "1", "0.00", "0.00");
        when(reportSaleRepository.topArticles(FIRST, LAST, null, null)).thenReturn(List.of(gift));
        when(reportSaleRepository.revenueByArticle(FIRST, LAST, null, null)).thenReturn(List.of(BigDecimal.ZERO));

        // Act
        var result = sut.getRanking(new ReportFilter(NOVEMBER, null, null));

        // Assert
        assertThat(result.items().getFirst().share()).isEqualByComparingTo("0.0");
    }

    /** One sale line of an article whose cost was known. */
    private static ArticleSales sales(String code, String quantity, String revenue, String cost) {
        return new ArticleSales(
                UUID.randomUUID(),
                code,
                "Article " + code,
                new BigDecimal(quantity),
                new BigDecimal(revenue),
                new BigDecimal(cost),
                1,
                1);
    }

    @Test
    void getSales_creditNotesExceedTheSales_isNegativeWithAZeroBasket() {
        // Arrange: a day with one sale of 2000 and the credit note of an older sale of 9000
        when(reportSaleRepository.totals(FIRST, LAST, null)).thenReturn(new SalesTotal(new BigDecimal("-7000.00"), 1));

        // Act
        var result = sut.getSales(new ReportFilter(NOVEMBER, null, null));

        // Assert
        assertThat(result.revenue()).isEqualByComparingTo("-7000");
        assertThat(result.salesCount()).isEqualTo(1);
        assertThat(result.averageBasket()).isEqualByComparingTo("0");
    }

    @Test
    void getSales_onlyACreditNote_hasAZeroBasketWithoutDividingByZero() {
        // Arrange
        when(reportSaleRepository.totals(FIRST, LAST, null)).thenReturn(new SalesTotal(new BigDecimal("-9000.00"), 0));

        // Act
        var result = sut.getSales(new ReportFilter(NOVEMBER, null, null));

        // Assert
        assertThat(result.revenue()).isEqualByComparingTo("-9000");
        assertThat(result.averageBasket()).isEqualByComparingTo("0");
    }

    @Test
    void getTrend_creditNoteTheNextDay_leavesTheDayOfTheSaleAndTakesItOffItsOwnDay() {
        // Arrange
        var amount = new BigDecimal("8500.00");
        when(reportSaleRepository.dailySales(FIRST, LAST, null, null))
                .thenReturn(List.of(new DailyRevenue(FIRST, amount)));
        when(reportSaleRepository.dailyReversals(FIRST, LAST, null, null))
                .thenReturn(List.of(new DailyRevenue(FIRST.plusDays(1), amount)));

        // Act
        var result = sut.getTrend(new ReportFilter(NOVEMBER, null, null));

        // Assert
        assertThat(result.get(0).revenue()).isEqualByComparingTo("8500");
        assertThat(result.get(1).revenue()).isEqualByComparingTo("-8500");
    }

    @Test
    void getRanges_articlesWithoutRange_makeOneNamedEntrySortedWithTheOthers() {
        // Arrange
        var botanika = new RangeRevenue(BOTANIKA, "BOTANIKA", "Botanika", new BigDecimal("2500.00"));
        var none = new RangeRevenue(null, null, null, new BigDecimal("7500.00"));
        when(reportSaleRepository.revenueByRange(FIRST, LAST, null)).thenReturn(List.of(botanika, none));

        // Act
        var result = sut.getRanges(new ReportFilter(NOVEMBER, null, null));

        // Assert
        assertThat(result.revenue()).isEqualByComparingTo("10000");
        assertThat(result.items()).extracting(ReportRangeRDto::label).containsExactly("Sans gamme", "Botanika");
        assertThat(result.items().getFirst().rangeId()).isNull();
        assertThat(result.items().getFirst().code()).isNull();
        assertThat(result.items().getFirst().share()).isEqualByComparingTo("75.0");
    }

    @Test
    void getRanges_rangeInTheRed_keepsItsAmountWithAZeroShare() {
        // Arrange
        var botanika = new RangeRevenue(BOTANIKA, "BOTANIKA", "Botanika", new BigDecimal("10000.00"));
        var zezika = new RangeRevenue(UUID.randomUUID(), "ZEZIKA", "Zezika", new BigDecimal("-4000.00"));
        when(reportSaleRepository.revenueByRange(FIRST, LAST, null)).thenReturn(List.of(zezika, botanika));

        // Act
        var result = sut.getRanges(new ReportFilter(NOVEMBER, null, null));

        // Assert
        assertThat(result.revenue()).isEqualByComparingTo("6000");
        assertThat(result.items()).extracting(ReportRangeRDto::code).containsExactly("BOTANIKA", "ZEZIKA");
        assertThat(result.items().get(0).share()).isEqualByComparingTo("100.0");
        assertThat(result.items().get(1).revenue()).isEqualByComparingTo("-4000");
        assertThat(result.items().get(1).share()).isEqualByComparingTo("0.0");
    }

    @Test
    void getRanking_anotherArticleInTheRed_neverGivesAShareAboveOneHundred() {
        // Arrange: 9000 sold, 6000 taken back on an article sold in an older period
        var soap = sales("SAV-1", "3", "9000.00", "3000.00");
        when(reportSaleRepository.topArticles(FIRST, LAST, null, null)).thenReturn(List.of(soap));
        when(reportSaleRepository.revenueByArticle(FIRST, LAST, null, null))
                .thenReturn(List.of(new BigDecimal("9000.00"), new BigDecimal("-6000.00")));

        // Act
        var result = sut.getRanking(new ReportFilter(NOVEMBER, null, null));

        // Assert
        assertThat(result.revenue()).isEqualByComparingTo("3000");
        assertThat(result.items().getFirst().share()).isEqualByComparingTo("100.0");
    }

    @Test
    void getSellers_twoSellers_areSortedByRevenue() {
        // Arrange
        var fara = new SellerSales(UUID.randomUUID(), new BigDecimal("-500.00"), 0);
        var miora = new SellerSales(UUID.randomUUID(), new BigDecimal("8500.00"), 2);
        when(reportSaleRepository.revenueBySeller(FIRST, LAST)).thenReturn(List.of(fara, miora));

        // Act
        var result = sut.getSellers(NOVEMBER);

        // Assert
        assertThat(result).extracting(ReportSellerRDto::sellerId).containsExactly(miora.sellerId(), fara.sellerId());
        assertThat(result.getFirst().salesCount()).isEqualTo(2);
    }
}
