package org.vvs.valimbavaka.feature.dashboard.service.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.stream.IntStream;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.vvs.valimbavaka.feature.commission.service.CommissionFollowUpService;
import org.vvs.valimbavaka.feature.dashboard.dto.SellerPerformanceRDto;
import org.vvs.valimbavaka.feature.dashboard.dto.TopArticleRDto;
import org.vvs.valimbavaka.feature.day.domain.DayStatus;
import org.vvs.valimbavaka.feature.day.dto.BusinessDayRDto;
import org.vvs.valimbavaka.feature.day.service.BusinessDayService;
import org.vvs.valimbavaka.feature.report.domain.ReportFilter;
import org.vvs.valimbavaka.feature.report.domain.ReportGranularity;
import org.vvs.valimbavaka.feature.report.domain.ReportPeriod;
import org.vvs.valimbavaka.feature.report.dto.ReportRankedArticleRDto;
import org.vvs.valimbavaka.feature.report.dto.ReportRankingRDto;
import org.vvs.valimbavaka.feature.report.dto.ReportSalesRDto;
import org.vvs.valimbavaka.feature.report.dto.ReportSellerRDto;
import org.vvs.valimbavaka.feature.report.service.ReportSalesService;
import org.vvs.valimbavaka.feature.user.domain.RoleName;
import org.vvs.valimbavaka.feature.user.dto.RoleRDto;
import org.vvs.valimbavaka.feature.user.dto.UserRDto;
import org.vvs.valimbavaka.feature.user.service.UserService;
import org.vvs.valimbavaka.shared.dto.PageQuery;
import org.vvs.valimbavaka.shared.dto.PageResponse;

@ExtendWith(MockitoExtension.class)
class DashboardOverviewServiceImplTest {

    /** 00:30 on 1 December in Antananarivo (UTC+3), still 30 November in UTC. */
    private static final Instant NOW = Instant.parse("2026-11-30T21:30:00Z");

    private static final LocalDate TODAY = LocalDate.of(2026, 12, 1);
    private static final ReportPeriod DECEMBER = ReportPeriod.containing(ReportGranularity.MONTH, TODAY);

    @Mock
    private BusinessDayService businessDayService;

    @Mock
    private ReportSalesService reportSalesService;

    @Mock
    private UserService userService;

    @Mock
    private CommissionFollowUpService commissionFollowUpService;

    private DashboardOverviewServiceImpl sut;

    @BeforeEach
    void setUp() {
        sut = new DashboardOverviewServiceImpl(
                businessDayService,
                reportSalesService,
                userService,
                new DashboardRankings(reportSalesService, userService, commissionFollowUpService),
                Clock.fixed(NOW, ZoneOffset.UTC));
    }

    @Test
    void getOverview_closedDay_givesTheRealTimesAndTheAuthorOfTheOpening() {
        // Arrange
        var admin = user("Hanta", "Rabe", null);
        var closedAt = NOW.plusSeconds(3600);
        stubMonth("0", List.of(), List.of());
        when(businessDayService.findToday())
                .thenReturn(
                        new BusinessDayRDto(UUID.randomUUID(), TODAY, DayStatus.CLOSED, List.of(), NOW, admin.id()));
        when(businessDayService.findTodayClosingTime()).thenReturn(closedAt);
        when(userService.getUserById(admin.id())).thenReturn(admin);

        // Act
        var overview = sut.getOverview();

        // Assert
        assertThat(overview.businessDate()).isEqualTo(TODAY);
        assertThat(overview.generatedAt()).isEqualTo(NOW);
        assertThat(overview.day().status()).isEqualTo(DayStatus.CLOSED);
        assertThat(overview.day().openedAt()).isEqualTo(NOW);
        assertThat(overview.day().openedByName()).isEqualTo("Hanta Rabe");
        assertThat(overview.day().closedAt()).isEqualTo(closedAt);
    }

    @Test
    void getOverview_dayNotOpened_inventsNothing() {
        // Arrange
        stubMonth("0", List.of(), List.of());

        // Act
        var overview = sut.getOverview();

        // Assert
        assertThat(overview.day().status()).isNull();
        assertThat(overview.day().openedAt()).isNull();
        assertThat(overview.day().openedByName()).isNull();
        assertThat(overview.month().target()).isNull();
        assertThat(overview.topArticles()).isEmpty();
        assertThat(overview.sellers()).isEmpty();
    }

    @Test
    void getOverview_severalTargets_addsThoseOfTheActiveSellers() {
        // Arrange
        var sellers = List.of(user("Miora", "A", "650000"), user("Fara", "B", null), user("Lova", "C", "450000"));
        stubMonth("598000", sellers, List.of());
        // Miora : 200 000 de ventes et 50 000 de prestations ; Fara n'a pas d'objectif, ses ventes n'y comptent pas
        when(commissionFollowUpService.getRevenueBySeller(any(), eq(DECEMBER.from()), eq(DECEMBER.to())))
                .thenReturn(Map.of(
                        sellers.get(0).id(), new BigDecimal("250000"),
                        sellers.get(1).id(), new BigDecimal("398000")));

        // Act
        var month = sut.getOverview().month();

        // Assert
        assertThat(month.revenue()).isEqualByComparingTo("598000");
        assertThat(month.target()).isEqualByComparingTo("1100000");
        assertThat(month.achieved()).isEqualByComparingTo("250000");
    }

    @Test
    void getOverview_sellers_keepsTheIdleOnesAndTheOnesDeactivatedWhoSold() {
        // Arrange
        var miora = user("Miora", "A", "650000");
        var fara = user("Fara", "B", null);
        var gone = user("Lova", "C", "450000");
        stubMonth(
                "300000",
                List.of(fara, miora),
                List.of(
                        new ReportSellerRDto(miora.id(), new BigDecimal("200000"), 7),
                        new ReportSellerRDto(gone.id(), new BigDecimal("100000"), 3)));
        when(userService.getUserById(gone.id())).thenReturn(gone);

        // Act
        var overview = sut.getOverview();

        // Assert
        assertThat(overview.sellers())
                .extracting(SellerPerformanceRDto::name)
                .containsExactly("Miora A", "Lova C", "Fara B");
        assertThat(overview.sellers().getFirst().salesCount()).isEqualTo(7);
        assertThat(overview.sellers().getLast().revenue()).isEqualByComparingTo("0");
        assertThat(overview.month().target()).isEqualByComparingTo("650000");
    }

    @Test
    void getOverview_longRanking_keepsTheFiveBestArticles() {
        // Arrange
        stubMonth("0", List.of(), List.of());
        var items = IntStream.rangeClosed(1, 10)
                .mapToObj(rank -> new ReportRankedArticleRDto(
                        UUID.randomUUID(),
                        "ART-" + rank,
                        "Savon",
                        BigDecimal.ONE,
                        BigDecimal.TEN,
                        null,
                        BigDecimal.ONE))
                .toList();
        when(reportSalesService.getRanking(new ReportFilter(DECEMBER, null, null)))
                .thenReturn(new ReportRankingRDto(10, BigDecimal.TEN, items));

        // Act
        var overview = sut.getOverview();

        // Assert
        assertThat(overview.topArticles())
                .extracting(TopArticleRDto::code)
                .containsExactly("ART-1", "ART-2", "ART-3", "ART-4", "ART-5");
    }

    private void stubMonth(String revenue, List<UserRDto> activeSellers, List<ReportSellerRDto> totals) {
        var filter = new ReportFilter(DECEMBER, null, null);
        when(userService.getActiveSellers(any(PageQuery.class)))
                .thenReturn(new PageResponse<>(activeSellers, 1, 100, activeSellers.size(), 1));
        when(reportSalesService.getSales(filter))
                .thenReturn(new ReportSalesRDto(new BigDecimal(revenue), 1, BigDecimal.ZERO));
        when(reportSalesService.getRanking(filter)).thenReturn(new ReportRankingRDto(10, BigDecimal.ZERO, List.of()));
        when(reportSalesService.getSellers(DECEMBER)).thenReturn(totals);
    }

    private static UserRDto user(String firstName, String lastName, @Nullable String target) {
        return new UserRDto(
                UUID.randomUUID(),
                firstName.toLowerCase(Locale.ROOT) + "@valimbavaka.mg",
                firstName,
                lastName,
                new RoleRDto(UUID.randomUUID(), RoleName.SELLER, null),
                null,
                null,
                target == null ? null : new BigDecimal(target),
                true,
                false,
                NOW,
                NOW);
    }
}
