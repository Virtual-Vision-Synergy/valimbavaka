package org.vvs.valimbavaka.feature.dayclosing.service.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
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
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.vvs.valimbavaka.feature.article.dto.ArticleRDto;
import org.vvs.valimbavaka.feature.article.service.ArticleService;
import org.vvs.valimbavaka.feature.dayclosing.domain.CashCount;
import org.vvs.valimbavaka.feature.dayclosing.domain.CashTotals;
import org.vvs.valimbavaka.feature.dayclosing.domain.ClosedDay;
import org.vvs.valimbavaka.feature.dayclosing.domain.ClosingGap;
import org.vvs.valimbavaka.feature.dayclosing.domain.ClosingGapReason;
import org.vvs.valimbavaka.feature.dayclosing.domain.ClosingGapStatus;
import org.vvs.valimbavaka.feature.dayclosing.domain.CountAuthor;
import org.vvs.valimbavaka.feature.dayclosing.domain.CountResult;
import org.vvs.valimbavaka.feature.dayclosing.domain.DayClosingCash;
import org.vvs.valimbavaka.feature.dayclosing.domain.DayClosingCount;
import org.vvs.valimbavaka.feature.dayclosing.repository.ClosingGapRepository;

/** Gaps kept by the lock (JR-09). */
@ExtendWith(MockitoExtension.class)
class ClosingGapRecorderTest {

    private static final Instant NOW = Instant.parse("2026-12-24T15:00:00Z");
    private static final ClosedDay DAY = new ClosedDay(UUID.randomUUID(), LocalDate.of(2026, 12, 24));
    private static final UUID STORE_ID = UUID.randomUUID();
    private static final UUID SOAP_ID = UUID.randomUUID();
    private static final CountAuthor SELLER = new CountAuthor(UUID.randomUUID(), true);
    private static final CountAuthor ADMIN = new CountAuthor(UUID.randomUUID(), false);

    @Mock
    private ClosingGapRepository gapRepository;

    @Mock
    private ArticleService articleService;

    @Mock
    private ClosingAuthor closingAuthor;

    private ClosingGapRecorder sut;

    @BeforeEach
    void setUp() {
        sut = new ClosingGapRecorder(gapRepository, articleService, closingAuthor, Clock.fixed(NOW, ZoneOffset.UTC));
    }

    @Test
    void record_gapOfASeller_waitsForTheAdministratorWithItsValue() {
        // Arrange: 2 soaps missing, 8 500 Ar each
        when(closingAuthor.current()).thenReturn(SELLER);
        stubPrice("8500");

        // Act
        sut.record(DAY, List.of(count("8", SELLER)), List.of());

        // Assert
        var gap = saved().getFirst();
        assertThat(gap.getStatus()).isEqualTo(ClosingGapStatus.TO_REVIEW);
        assertThat(gap.units()).isEqualByComparingTo("-2");
        assertThat(gap.getValueAmount()).isEqualByComparingTo("-17000");
        assertThat(gap.getCountedBy()).isEqualTo(SELLER.userId());
    }

    @Test
    void record_gapCountedAndLockedByTheAdministrator_isAlreadyReviewed() {
        // Arrange
        when(closingAuthor.current()).thenReturn(ADMIN);
        stubPrice("8500");

        // Act
        sut.record(DAY, List.of(count("8", ADMIN)), List.of());

        // Assert
        var gap = saved().getFirst();
        assertThat(gap.getStatus()).isEqualTo(ClosingGapStatus.REVIEWED);
        assertThat(gap.getFinalReason()).isEqualTo(ClosingGapReason.LOSS);
        assertThat(gap.getReviewedAt()).isEqualTo(NOW);
    }

    @Test
    void record_gapOfASellerLockedByTheAdministrator_stillWaits() {
        // Arrange
        when(closingAuthor.current()).thenReturn(ADMIN);
        stubPrice("8500");

        // Act
        sut.record(DAY, List.of(count("8", SELLER)), List.of());

        // Assert
        assertThat(saved().getFirst().getStatus()).isEqualTo(ClosingGapStatus.TO_REVIEW);
    }

    @Test
    void record_cashGapSeenThenGone_isKeptWithoutAmount() {
        // Arrange: 5 000 Ar missing twice, then the till is right after another count
        when(closingAuthor.current()).thenReturn(SELLER);
        var totals = CashTotals.ofCash(new BigDecimal("100000"));
        var cash = DayClosingCash.create(DAY.id(), STORE_ID, totals);
        for (var amount : List.of("95000", "95000", "100000")) {
            cash.count(new CashCount(new BigDecimal(amount), null, null, NOW, SELLER), totals);
        }

        // Act
        sut.record(DAY, List.of(), List.of(cash));

        // Assert
        var gap = saved().getFirst();
        assertThat(gap.getArticleId()).isNull();
        assertThat(gap.units()).isEqualByComparingTo("0");
        assertThat(gap.getSeenGap()).isEqualByComparingTo("-5000");
    }

    @Test
    void record_everythingMatches_keepsNothing() {
        // Arrange
        when(closingAuthor.current()).thenReturn(SELLER);

        // Act
        sut.record(DAY, List.of(count("10", SELLER)), List.of());

        // Assert
        assertThat(saved()).isEmpty();
    }

    private void stubPrice(String price) {
        var article = mock(ArticleRDto.class);
        when(article.id()).thenReturn(SOAP_ID);
        when(article.price()).thenReturn(new BigDecimal(price));
        when(articleService.getArticlesByIds(Set.of(SOAP_ID))).thenReturn(List.of(article));
    }

    private static DayClosingCount count(String counted, CountAuthor author) {
        var quantity = new BigDecimal(counted);
        var result = new CountResult(quantity, BigDecimal.TEN, ClosingGapReason.LOSS, "tombé", NOW, author);
        return DayClosingCount.create(DAY.id(), STORE_ID, SOAP_ID, result);
    }

    @SuppressWarnings("unchecked")
    private List<ClosingGap> saved() {
        var captor = ArgumentCaptor.forClass(List.class);
        verify(gapRepository).saveAll(captor.capture());
        return (List<ClosingGap>) captor.getValue();
    }
}
