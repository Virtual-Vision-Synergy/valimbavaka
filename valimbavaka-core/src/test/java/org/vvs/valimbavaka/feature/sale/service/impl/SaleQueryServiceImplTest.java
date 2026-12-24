package org.vvs.valimbavaka.feature.sale.service.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import org.vvs.valimbavaka.feature.sale.domain.PaymentMethod;
import org.vvs.valimbavaka.feature.sale.domain.SaleFilter;
import org.vvs.valimbavaka.feature.sale.repository.SaleQueryRepository;
import org.vvs.valimbavaka.feature.sale.service.SaleService;
import org.vvs.valimbavaka.shared.dto.PageQuery;
import org.vvs.valimbavaka.shared.dto.SortDirection;

@ExtendWith(MockitoExtension.class)
class SaleQueryServiceImplTest {

    /** 21:30 UTC on 7 November = 00:30 on 8 November in Madagascar (UTC+3). */
    private static final Clock JUST_AFTER_MIDNIGHT = Clock.fixed(Instant.parse("2026-11-07T21:30:00Z"), ZoneOffset.UTC);

    private static final LocalDate TODAY = LocalDate.of(2026, 11, 8);
    private static final UUID COLLEAGUE = UUID.randomUUID();
    private static final UUID FACEBOOK = UUID.randomUUID();
    private static final SaleFilter NO_FILTER = new SaleFilter(null, null, null);
    private static final PageQuery FIRST_PAGE = new PageQuery(1, 20, null, null, null);

    @Mock
    private SaleQueryRepository saleQueryRepository;

    @Mock
    private SaleSummaryAssembler summaryAssembler;

    @Mock
    private SaleService saleService;

    @Captor
    private ArgumentCaptor<Pageable> pageable;

    private SaleQueryServiceImpl sut;

    @BeforeEach
    void setUp() {
        sut = new SaleQueryServiceImpl(saleQueryRepository, summaryAssembler, saleService, JUST_AFTER_MIDNIGHT);
    }

    @Test
    void getSales_withoutDate_readsTodayInMadagascarTimeAndSkipsTheLinesOfAnEmptyPage() {
        // Arrange
        whenSearchedReturn(Page.empty());

        // Act
        sut.getSales(FIRST_PAGE, NO_FILTER);

        // Assert
        verify(saleQueryRepository).searchIds(eq(TODAY), eq(NO_FILTER), any(Pageable.class));
        verify(saleQueryRepository, never()).findWithLinesByIdIn(anyCollection());
    }

    @Test
    void getSales_everyFilter_keepsTheRequestedDayChannelSellerAndPaymentMethod() {
        // Arrange
        whenSearchedReturn(Page.empty());
        var day = LocalDate.of(2026, 11, 2);
        var filter = new SaleFilter(day, FACEBOOK, COLLEAGUE, PaymentMethod.MVOLA);

        // Act
        sut.getSales(FIRST_PAGE, filter);

        // Assert
        verify(saleQueryRepository).searchIds(eq(day), eq(filter), any(Pageable.class));
    }

    @Test
    void getSales_sortOutsideTheWhitelist_fallsBackToTheMostRecentFirst() {
        // Arrange
        whenSearchedReturn(Page.empty());

        // Act
        sut.getSales(new PageQuery(2, 100, null, "unitCost", null), NO_FILTER);

        // Assert
        verify(saleQueryRepository).searchIds(eq(TODAY), eq(NO_FILTER), pageable.capture());
        assertThat(pageable.getValue().getPageNumber()).isEqualTo(1);
        assertThat(pageable.getValue().getPageSize()).isEqualTo(100);
        assertThat(pageable.getValue().getSort()).isEqualTo(Sort.by(Sort.Direction.DESC, "createdAt"));
    }

    @Test
    void getSales_sortOnTheTotal_isKept() {
        // Arrange
        whenSearchedReturn(Page.empty());

        // Act
        sut.getSales(new PageQuery(1, 20, null, "total", SortDirection.ASC), NO_FILTER);

        // Assert
        verify(saleQueryRepository).searchIds(eq(TODAY), eq(NO_FILTER), pageable.capture());
        assertThat(pageable.getValue().getSort()).isEqualTo(Sort.by(Sort.Direction.ASC, "total"));
    }

    @Test
    void getSales_secondPage_returnsTheCountsAndTheRowsInThePageOrder() {
        // Arrange
        var ids = List.of(UUID.randomUUID(), UUID.randomUUID());
        whenSearchedReturn(new PageImpl<>(ids, PageRequest.of(1, 2), 5));
        when(saleQueryRepository.findWithLinesByIdIn(ids)).thenReturn(List.of());
        when(summaryAssembler.toRDtos(ids, List.of())).thenReturn(List.of());

        // Act
        var result = sut.getSales(new PageQuery(2, 2, null, null, null), NO_FILTER);

        // Assert
        assertThat(result.page()).isEqualTo(2);
        assertThat(result.pageSize()).isEqualTo(2);
        assertThat(result.totalCount()).isEqualTo(5);
        assertThat(result.totalPages()).isEqualTo(3);
        verify(summaryAssembler).toRDtos(ids, List.of());
    }

    private void whenSearchedReturn(Page<UUID> page) {
        when(saleQueryRepository.searchIds(any(), any(), any())).thenReturn(page);
    }
}
