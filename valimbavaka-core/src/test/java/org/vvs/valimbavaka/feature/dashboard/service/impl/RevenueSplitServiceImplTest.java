package org.vvs.valimbavaka.feature.dashboard.service.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.vvs.valimbavaka.feature.dashboard.dto.ChannelShareRDto;
import org.vvs.valimbavaka.feature.dashboard.dto.RangeShareRDto;
import org.vvs.valimbavaka.feature.referential.dto.ProductRangeRDto;
import org.vvs.valimbavaka.feature.referential.service.ReferentialService;
import org.vvs.valimbavaka.feature.report.domain.ReportFilter;
import org.vvs.valimbavaka.feature.report.domain.ReportGranularity;
import org.vvs.valimbavaka.feature.report.domain.ReportPeriod;
import org.vvs.valimbavaka.feature.report.dto.ReportRangeRDto;
import org.vvs.valimbavaka.feature.report.dto.ReportRangesRDto;
import org.vvs.valimbavaka.feature.report.service.ReportSalesService;
import org.vvs.valimbavaka.feature.sale.dto.ChannelDashboardRDto;
import org.vvs.valimbavaka.feature.sale.dto.ChannelSalesRDto;
import org.vvs.valimbavaka.feature.sale.service.ChannelDashboardService;
import org.vvs.valimbavaka.shared.dto.PageQuery;
import org.vvs.valimbavaka.shared.dto.PageResponse;

@ExtendWith(MockitoExtension.class)
class RevenueSplitServiceImplTest {

    /** 00:30 on 2026-11-12 in Antananarivo (UTC+3), still the 11th in UTC. */
    private static final Instant NOW = Instant.parse("2026-11-11T21:30:00Z");

    private static final LocalDate TODAY = LocalDate.of(2026, 11, 12);

    private static final ProductRangeRDto BOTANIKA = new ProductRangeRDto(UUID.randomUUID(), "BOTANIKA", "Botanika");
    private static final ProductRangeRDto ZEZIKA = new ProductRangeRDto(UUID.randomUUID(), "ZEZIKA", "Zezika");
    private static final ProductRangeRDto SOLIKA = new ProductRangeRDto(UUID.randomUUID(), "SOLIKA", "Solika");

    @Mock
    private ReportSalesService reportSalesService;

    @Mock
    private ChannelDashboardService channelDashboardService;

    @Mock
    private ReferentialService referentialService;

    @Test
    void getToday_withSales_returnsRangesBestFirstWithSharesAddingUpToOneHundred() {
        // Arrange
        var sut = serviceAt(NOW);
        stubRanges(BOTANIKA, ZEZIKA, SOLIKA);
        stubSold(sold(ZEZIKA, "562000", "43.8"), sold(SOLIKA, "436000", "33.9"), sold(BOTANIKA, "286000", "22.3"));
        stubChannels();

        // Act
        var split = sut.getToday();

        // Assert
        assertThat(split.date()).isEqualTo(TODAY);
        assertThat(split.byRange()).extracting(RangeShareRDto::code).containsExactly("ZEZIKA", "SOLIKA", "BOTANIKA");
        assertThat(split.byRange())
                .extracting(RangeShareRDto::sharePercent)
                .containsExactly(new BigDecimal("43.8"), new BigDecimal("33.9"), new BigDecimal("22.3"));
        assertThat(split.byRange().getFirst().revenue()).isEqualByComparingTo("562000");
    }

    @Test
    void getToday_withSales_returnsChannelsInTheOrderOfTheChannelDashboardWithBalancedShares() {
        // Arrange
        var sut = serviceAt(NOW);
        stubRanges(BOTANIKA);
        stubSold();
        stubChannels(channel("Boutique", "100"), channel("Facebook", "100"), channel(null, "100"));

        // Act
        var split = sut.getToday();

        // Assert
        assertThat(split.byChannel()).extracting(ChannelShareRDto::label).containsExactly("Boutique", "Facebook", null);
        assertThat(split.byChannel())
                .extracting(ChannelShareRDto::sharePercent)
                .containsExactly(new BigDecimal("33.4"), new BigDecimal("33.3"), new BigDecimal("33.3"));
    }

    @Test
    void getToday_noSaleAtAll_returnsEveryRangeAndChannelAtZero() {
        // Arrange
        var sut = serviceAt(NOW);
        stubRanges(BOTANIKA, ZEZIKA);
        stubSold();
        var store = new ChannelSalesRDto(UUID.randomUUID(), "Boutique", BigDecimal.ZERO, 0, BigDecimal.ZERO);
        stubChannels(store);

        // Act
        var split = sut.getToday();

        // Assert
        assertThat(split.byRange()).hasSize(2);
        assertThat(split.byRange()).allSatisfy(range -> {
            assertThat(range.revenue()).isEqualByComparingTo("0");
            assertThat(range.sharePercent()).isEqualByComparingTo("0.0");
        });
        assertThat(split.byChannel()).singleElement().satisfies(channel -> {
            assertThat(channel.revenue()).isEqualByComparingTo("0");
            assertThat(channel.sharePercent()).isEqualByComparingTo("0.0");
        });
    }

    @Test
    void getToday_noActiveRange_returnsAnEmptyRangeList() {
        // Arrange
        var sut = serviceAt(NOW);
        stubRanges();
        stubSold();
        stubChannels();

        // Act
        var split = sut.getToday();

        // Assert
        assertThat(split.byRange()).isEmpty();
        assertThat(split.byChannel()).isEmpty();
    }

    @Test
    void getToday_lateEveningUtc_readsTheAntananarivoDay() {
        // Arrange
        var sut = serviceAt(NOW);
        stubRanges(BOTANIKA);
        stubSold(sold(BOTANIKA, "8500", "100.0"));
        stubChannels();

        // Act
        var split = sut.getToday();

        // Assert: the range was read for the 12th (stubbed for that day only), not for the 11th
        assertThat(split.date()).isEqualTo(TODAY);
        assertThat(split.byRange().getFirst().revenue()).isEqualByComparingTo("8500");
        assertThat(split.byRange().getFirst().sharePercent()).isEqualByComparingTo("100.0");
    }

    private RevenueSplitServiceImpl serviceAt(Instant instant) {
        return new RevenueSplitServiceImpl(
                reportSalesService, channelDashboardService, referentialService, Clock.fixed(instant, ZoneOffset.UTC));
    }

    private void stubRanges(ProductRangeRDto... ranges) {
        var items = List.of(ranges);
        when(referentialService.getProductRanges(any(PageQuery.class)))
                .thenReturn(new PageResponse<>(items, 1, 100, items.size(), 1));
    }

    private void stubSold(ReportRangeRDto... items) {
        var period = ReportPeriod.containing(ReportGranularity.DAY, TODAY);
        var revenue = Stream.of(items).map(ReportRangeRDto::revenue).reduce(BigDecimal.ZERO, BigDecimal::add);
        when(reportSalesService.getRanges(new ReportFilter(period, null, null)))
                .thenReturn(new ReportRangesRDto(revenue, List.of(items)));
    }

    private static ReportRangeRDto sold(ProductRangeRDto range, String revenue, String share) {
        return new ReportRangeRDto(
                range.id(), range.code(), range.label(), new BigDecimal(revenue), new BigDecimal(share));
    }

    private static ChannelSalesRDto channel(@Nullable String label, String revenue) {
        return new ChannelSalesRDto(UUID.randomUUID(), label, new BigDecimal(revenue), 1, new BigDecimal("33.3"));
    }

    private void stubChannels(ChannelSalesRDto... channels) {
        when(channelDashboardService.getDashboard(TODAY, TODAY))
                .thenReturn(new ChannelDashboardRDto(TODAY, TODAY, BigDecimal.ZERO, 0, List.of(channels)));
    }

    @Test
    void getToday_articlesWithoutRange_areKeptAndTheIdleRangesFollowAtZero() {
        // Arrange
        var sut = serviceAt(NOW);
        stubRanges(BOTANIKA, ZEZIKA);
        var none = new ReportRangeRDto(null, null, "Sans gamme", new BigDecimal("8500"), new BigDecimal("100.0"));
        stubSold(none);
        stubChannels();

        // Act
        var split = sut.getToday();

        // Assert
        assertThat(split.byRange())
                .extracting(RangeShareRDto::label)
                .containsExactly("Sans gamme", "Botanika", "Zezika");
        assertThat(split.byRange().getFirst().rangeId()).isNull();
        assertThat(split.byRange().getLast().sharePercent()).isEqualByComparingTo("0.0");
    }

    @Test
    void getToday_channelInTheRed_hasAZeroShareAndTheOthersAddUpToOneHundred() {
        // Arrange
        var sut = serviceAt(NOW);
        stubRanges();
        stubSold();
        stubChannels(channel("Boutique", "10000"), channel("Facebook", "-4000"));

        // Act
        var split = sut.getToday();

        // Assert
        assertThat(split.byChannel())
                .extracting(ChannelShareRDto::sharePercent)
                .containsExactly(new BigDecimal("100.0"), new BigDecimal("0.0"));
        assertThat(split.byChannel().getLast().revenue()).isEqualByComparingTo("-4000");
    }
}
