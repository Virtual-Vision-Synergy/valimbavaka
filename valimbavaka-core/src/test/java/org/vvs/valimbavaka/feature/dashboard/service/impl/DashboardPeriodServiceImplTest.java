package org.vvs.valimbavaka.feature.dashboard.service.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.vvs.valimbavaka.core.exception.BusinessException;
import org.vvs.valimbavaka.feature.commission.service.CommissionFollowUpService;
import org.vvs.valimbavaka.feature.dashboard.dto.ChannelShareRDto;
import org.vvs.valimbavaka.feature.dashboard.dto.PeriodKpiRDto;
import org.vvs.valimbavaka.feature.dashboard.dto.RangeShareRDto;
import org.vvs.valimbavaka.feature.dashboard.dto.SellerPerformanceRDto;
import org.vvs.valimbavaka.feature.dashboard.service.RevenueSplitService;
import org.vvs.valimbavaka.feature.expense.dto.ExpenseSummaryRDto;
import org.vvs.valimbavaka.feature.expense.service.ExpenseService;
import org.vvs.valimbavaka.feature.report.domain.ReportFilter;
import org.vvs.valimbavaka.feature.report.domain.ReportPeriod;
import org.vvs.valimbavaka.feature.report.dto.ReportRankingRDto;
import org.vvs.valimbavaka.feature.report.dto.ReportSalesRDto;
import org.vvs.valimbavaka.feature.report.dto.ReportSellerRDto;
import org.vvs.valimbavaka.feature.report.dto.ReportTrendPointRDto;
import org.vvs.valimbavaka.feature.report.service.ReportSalesService;
import org.vvs.valimbavaka.feature.user.domain.RoleName;
import org.vvs.valimbavaka.feature.user.dto.RoleRDto;
import org.vvs.valimbavaka.feature.user.dto.UserRDto;
import org.vvs.valimbavaka.feature.user.service.UserService;
import org.vvs.valimbavaka.shared.dto.PageQuery;
import org.vvs.valimbavaka.shared.dto.PageResponse;

/** DSH-05: figures of a chosen period, compared with as many days just before. */
@ExtendWith(MockitoExtension.class)
class DashboardPeriodServiceImplTest {

    /** 00:30 on 1 December in Antananarivo (UTC+3), still 30 November in UTC. */
    private static final Instant NOW = Instant.parse("2026-11-30T21:30:00Z");

    private static final LocalDate FROM = LocalDate.of(2026, 11, 10);
    private static final LocalDate TO = LocalDate.of(2026, 11, 12);
    private static final ReportPeriod PERIOD = ReportPeriod.between(FROM, TO);
    private static final ReportPeriod PREVIOUS =
            ReportPeriod.between(LocalDate.of(2026, 11, 7), LocalDate.of(2026, 11, 9));

    @Mock
    private ReportSalesService reportSalesService;

    @Mock
    private RevenueSplitService revenueSplitService;

    @Mock
    private ExpenseService expenseService;

    @Mock
    private UserService userService;

    @Mock
    private CommissionFollowUpService commissionFollowUpService;

    private DashboardPeriodServiceImpl sut;

    @BeforeEach
    void setUp() {
        sut = new DashboardPeriodServiceImpl(
                reportSalesService,
                revenueSplitService,
                expenseService,
                new DashboardRankings(reportSalesService, userService, commissionFollowUpService),
                Clock.fixed(NOW, ZoneOffset.UTC));
        lenient()
                .when(userService.getActiveSellers(any(PageQuery.class)))
                .thenReturn(new PageResponse<>(List.of(), 1, 100, 0, 1));
        lenient()
                .when(reportSalesService.getRanking(any(ReportFilter.class)))
                .thenReturn(new ReportRankingRDto(10, BigDecimal.ZERO, List.of()));
    }

    @Test
    void getPeriod_salesAndExpenses_comparesEachFigureWithAsManyDaysBefore() {
        // Arrange
        stubSales(PERIOD, "300000", 12, "25000", "50000");
        stubSales(PREVIOUS, "200000", 10, "20000", "0");

        // Act
        var result = sut.getPeriod(FROM, TO);

        // Assert
        assertThat(result.previousFrom()).isEqualTo(PREVIOUS.from());
        assertThat(result.previousTo()).isEqualTo(PREVIOUS.to());
        assertKpi(result.kpis().revenue(), "300000", "200000", "50.0");
        assertKpi(result.kpis().expenses(), "50000", "0", null);
        assertKpi(result.kpis().net(), "250000", "200000", "25.0");
        assertKpi(result.kpis().salesCount(), "12", "10", "20.0");
        assertKpi(result.kpis().averageBasket(), "25000", "20000", "25.0");
    }

    @Test
    void getPeriod_creditNotesAboveTheSalesBefore_givesNoPercentage() {
        // Arrange
        stubSales(PERIOD, "10000", 1, "10000", "15000");
        stubSales(PREVIOUS, "-8500", 0, "0", "0");

        // Act
        var kpis = sut.getPeriod(FROM, TO).kpis();

        // Assert
        assertKpi(kpis.revenue(), "10000", "-8500", null);
        assertKpi(kpis.net(), "-5000", "-8500", null);
    }

    @Test
    void getPeriod_twoDates_readsTheCurveAndTheSplitOfThatPeriod() {
        // Arrange
        stubSales(PERIOD, "0", 0, "0", "0");
        stubSales(PREVIOUS, "0", 0, "0", "0");
        var points = PERIOD.points().stream()
                .map(day -> new ReportTrendPointRDto(day, BigDecimal.ZERO))
                .toList();
        var ranges = List.of(new RangeShareRDto(null, null, "Sans gamme", BigDecimal.ONE, BigDecimal.TEN));
        var channels = List.of(new ChannelShareRDto(UUID.randomUUID(), "Boutique", BigDecimal.ONE, BigDecimal.TEN));
        when(reportSalesService.getTrend(new ReportFilter(PERIOD, null, null))).thenReturn(points);
        when(revenueSplitService.getRanges(PERIOD)).thenReturn(ranges);
        when(revenueSplitService.getChannels(PERIOD)).thenReturn(channels);

        // Act
        var result = sut.getPeriod(FROM, TO);

        // Assert
        assertThat(result.points()).isEqualTo(points);
        assertThat(result.byRange()).isEqualTo(ranges);
        assertThat(result.byChannel()).isEqualTo(channels);
    }

    @Test
    void getPeriod_daysOfAMonth_leavesTheMonthlyTargetOfTheSellersOut() {
        // Arrange
        var miora = seller();
        stubSeller(miora, PERIOD);

        // Act
        var sellers = sut.getPeriod(FROM, TO).sellers();

        // Assert
        assertThat(sellers)
                .containsExactly(
                        new SellerPerformanceRDto(miora.id(), "Miora Rakoto", new BigDecimal("42000"), 3, null, null));
    }

    @Test
    void getPeriod_wholeMonthOrCurrentMonthToDate_keepsTheMonthlyTarget() {
        // Arrange: today is 1 December
        var miora = seller();
        var november = ReportPeriod.between(LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 30));
        var december = ReportPeriod.between(LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 1));
        stubSeller(miora, november);
        stubSeller(miora, december);

        // Act + Assert
        for (var month : List.of(november, december)) {
            assertThat(sut.getPeriod(month.from(), month.to())
                            .sellers()
                            .getFirst()
                            .target())
                    .isEqualByComparingTo("650000");
        }
    }

    @Test
    void getPeriod_fromTheFirstOfAnEarlierMonthToToday_leavesTheMonthlyTargetOut() {
        // Arrange
        var miora = seller();
        var twoMonths = ReportPeriod.between(LocalDate.of(2026, 11, 1), LocalDate.of(2026, 12, 1));
        stubSeller(miora, twoMonths);

        // Act + Assert
        assertThat(sut.getPeriod(twoMonths.from(), twoMonths.to())
                        .sellers()
                        .getFirst()
                        .target())
                .isNull();
    }

    @Test
    void getPeriod_withoutDates_readsTheLastSevenDaysOfAntananarivo() {
        // Arrange
        var week = ReportPeriod.between(LocalDate.of(2026, 11, 25), LocalDate.of(2026, 12, 1));
        stubSales(week, "0", 0, "0", "0");
        stubSales(week.previous(), "0", 0, "0", "0");

        // Act
        var result = sut.getPeriod(null, null);

        // Assert
        assertThat(result.from()).isEqualTo(week.from());
        assertThat(result.to()).isEqualTo(week.to());
        assertThat(result.previousFrom()).isEqualTo(LocalDate.of(2026, 11, 18));
        assertThat(result.previousTo()).isEqualTo(LocalDate.of(2026, 11, 24));
    }

    @Test
    void getPeriod_longestPeriod_isAccepted() {
        // Arrange
        var longest = ReportPeriod.between(TO.minusDays(365), TO);
        stubSales(longest, "0", 0, "0", "0");
        stubSales(longest.previous(), "0", 0, "0", "0");

        // Act + Assert
        assertThat(sut.getPeriod(longest.from(), TO).from()).isEqualTo(longest.from());
    }

    @Test
    void getPeriod_unusablePeriod_isRefusedBeforeAnyReading() {
        // Act + Assert
        assertThatThrownBy(() -> sut.getPeriod(FROM, null))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("date de fin");
        assertThatThrownBy(() -> sut.getPeriod(null, TO)).isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> sut.getPeriod(TO, FROM))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("précéder");
        assertThatThrownBy(() -> sut.getPeriod(TO.minusDays(366), TO))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("366 jours");
        verifyNoInteractions(reportSalesService, revenueSplitService, expenseService);
    }

    /** One active seller who sold in the period; the other figures are at zero. */
    private void stubSeller(UserRDto seller, ReportPeriod period) {
        stubSales(period, "0", 0, "0", "0");
        stubSales(period.previous(), "0", 0, "0", "0");
        lenient()
                .when(userService.getActiveSellers(any(PageQuery.class)))
                .thenReturn(new PageResponse<>(List.of(seller), 1, 100, 1, 1));
        when(reportSalesService.getSellers(period))
                .thenReturn(List.of(new ReportSellerRDto(seller.id(), new BigDecimal("42000"), 3)));
    }

    private void stubSales(ReportPeriod period, String revenue, long count, String basket, String expenses) {
        when(reportSalesService.getSales(new ReportFilter(period, null, null)))
                .thenReturn(new ReportSalesRDto(new BigDecimal(revenue), count, new BigDecimal(basket)));
        when(expenseService.getSummary(period.from(), period.to()))
                .thenReturn(new ExpenseSummaryRDto(
                        period.from(), period.to(), 1, new BigDecimal(expenses), BigDecimal.ZERO, List.of()));
    }

    private static void assertKpi(PeriodKpiRDto kpi, String value, String previous, @Nullable String change) {
        assertThat(kpi.value()).isEqualByComparingTo(value);
        assertThat(kpi.previousValue()).isEqualByComparingTo(previous);
        if (change == null) {
            assertThat(kpi.changePercent()).isNull();
        } else {
            assertThat(kpi.changePercent()).isEqualByComparingTo(change);
        }
    }

    private static UserRDto seller() {
        return new UserRDto(
                UUID.randomUUID(),
                "miora@valimbavaka.mg",
                "Miora",
                "Rakoto",
                new RoleRDto(UUID.randomUUID(), RoleName.SELLER, null),
                null,
                null,
                new BigDecimal("650000"),
                true,
                false,
                NOW,
                NOW);
    }
}
