package org.vvs.valimbavaka.feature.commission.service.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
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
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import org.vvs.valimbavaka.core.exception.BusinessException;
import org.vvs.valimbavaka.feature.commission.domain.CommissionBase;
import org.vvs.valimbavaka.feature.commission.domain.CommissionRatePeriod;
import org.vvs.valimbavaka.feature.commission.domain.CommissionRateSource;
import org.vvs.valimbavaka.feature.commission.domain.CommissionRateTerms;
import org.vvs.valimbavaka.feature.commission.domain.CommissionRule;
import org.vvs.valimbavaka.feature.commission.domain.CommissionRuleDetails;
import org.vvs.valimbavaka.feature.commission.repository.CommissionRatePeriodRepository;

/** Dated commission rates (COM-05): one period per day, a past date replaces what followed. */
@ExtendWith(MockitoExtension.class)
class CommissionRateHistoryTest {

    private static final UUID SELLER_ID = UUID.randomUUID();
    private static final UUID SHOP_ID = UUID.randomUUID();
    private static final UUID RULE_ID = UUID.randomUUID();
    private static final UUID OTHER_RULE_ID = UUID.randomUUID();
    /** 22:30 UTC on the 20th is already the 21st in Madagascar. */
    private static final Instant NOW = Instant.parse("2026-12-20T22:30:00Z");

    private static final LocalDate TODAY = LocalDate.of(2026, 12, 21);
    private static final LocalDate FIRST = LocalDate.of(2026, 12, 1);

    @Mock
    private CommissionRatePeriodRepository periodRepository;

    private CommissionRateHistory sut;

    @BeforeEach
    void setUp() {
        sut = new CommissionRateHistory(periodRepository, Clock.fixed(NOW, ZoneOffset.UTC));
    }

    @Test
    void effectiveDate_todayOrBefore_isAcceptedAndTomorrowIsRefused() {
        assertThat(sut.effectiveDate(null)).isEqualTo(TODAY);
        assertThat(sut.effectiveDate(TODAY)).isEqualTo(TODAY);
        assertThat(sut.effectiveDate(FIRST)).isEqualTo(FIRST);
        assertThatThrownBy(() -> sut.effectiveDate(TODAY.plusDays(1)))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("futur");
    }

    @Test
    void recordSellerRate_newRate_startsAPeriodTodayAndKeepsThePast() {
        // Arrange
        var past = seller(FIRST, "5.00");
        givenSeller(past);

        // Act
        sut.recordSellerRate(SELLER_ID, new BigDecimal("8"));

        // Assert
        var saved = savedPeriod();
        assertThat(saved.getEffectiveFrom()).isEqualTo(TODAY);
        assertThat(saved.getRate()).isEqualTo(new BigDecimal("8.00"));
        assertThat(saved.getBase()).isEqualTo(CommissionBase.REVENUE);
        assertThat(past.getRate()).isEqualByComparingTo("5");
    }

    @Test
    void recordSellerRate_secondChangeOfTheDay_replacesTheFirst() {
        // Arrange
        var today = seller(TODAY, "8.00");
        givenSeller(seller(FIRST, "5.00"), today);

        // Act
        sut.recordSellerRate(SELLER_ID, new BigDecimal("12"));

        // Assert
        assertThat(today.getRate()).isEqualByComparingTo("12");
        verify(periodRepository, never()).save(any());
    }

    @Test
    void recordSalonServiceRate_newServiceWithoutRate_recordsTheAbsenceOfRate() {
        // Arrange : sans cette période, un taux donné plus tard vaudrait pour les prestations passées
        var serviceId = UUID.randomUUID();
        when(periodRepository.findByOriginAndTargetIdOrderByEffectiveFrom(
                        CommissionRateSource.SALON_SERVICE, serviceId))
                .thenReturn(List.of());

        // Act
        sut.recordSalonServiceRate(serviceId, null);

        // Assert
        assertThat(savedPeriod().terms()).isEqualTo(CommissionRateTerms.NO_RATE);
    }

    @Test
    void applyRule_sameTerms_changesNothing() {
        // Arrange
        givenChannel(channel(FIRST, "3.00", RULE_ID));

        // Act
        var changed = sut.applyRule(rule("3"), TODAY);

        // Assert
        assertThat(changed).isFalse();
        verify(periodRepository, never()).save(any());
    }

    @Test
    void applyRule_backdated_replacesEveryPeriodSinceThatDate() {
        // Arrange : une autre règle depuis le 1er, puis plus aucune depuis le 15
        var before = channel(FIRST, "2.00", OTHER_RULE_ID);
        var after = channelWithoutRule(LocalDate.of(2026, 12, 15));
        givenChannel(before, after);

        // Act
        var changed = sut.applyRule(rule("3"), LocalDate.of(2026, 12, 10));

        // Assert
        assertThat(changed).isTrue();
        assertThat(savedPeriod().getEffectiveFrom()).isEqualTo(LocalDate.of(2026, 12, 10));
        assertThat(before.getRuleId()).isEqualTo(OTHER_RULE_ID);
        assertThat(after.getRuleId()).isEqualTo(RULE_ID);
        assertThat(after.getRate()).isEqualByComparingTo("3");
    }

    @Test
    void withdrawRule_inForce_leavesTheChannelWithoutRuleFromThatDate() {
        // Arrange
        var inForce = channel(FIRST, "3.00", RULE_ID);
        givenChannel(inForce);

        // Act
        sut.withdrawRule(RULE_ID, SHOP_ID, TODAY);

        // Assert
        assertThat(savedPeriod().terms()).isEqualTo(CommissionRateTerms.NO_RATE);
        assertThat(inForce.getRate()).isEqualByComparingTo("3");
    }

    @Test
    void withdrawRule_backdated_keepsWhatAnotherRuleGave() {
        // Arrange : l'autre règle jusqu'au 9, celle-ci depuis le 10
        var other = channel(LocalDate.of(2026, 12, 5), "2.00", OTHER_RULE_ID);
        var withdrawn = channel(LocalDate.of(2026, 12, 10), "3.00", RULE_ID);
        givenChannel(other, withdrawn);

        // Act
        sut.withdrawRule(RULE_ID, SHOP_ID, FIRST);

        // Assert
        assertThat(other.getRate()).isEqualByComparingTo("2");
        assertThat(withdrawn.terms()).isEqualTo(CommissionRateTerms.NO_RATE);
        verify(periodRepository, never()).save(any());
    }

    @Test
    void inForceSince_consecutivePeriodsWithTheSameTerms_givesTheFirstDay() {
        // Arrange
        when(periodRepository.findByOriginAndTargetIdInOrderByEffectiveFrom(
                        CommissionRateSource.SALES_CHANNEL, List.of(SHOP_ID)))
                .thenReturn(List.of(
                        channel(CommissionRatePeriod.ORIGIN, "2.00", RULE_ID),
                        channel(FIRST, "3.00", RULE_ID),
                        channel(TODAY, "3.00", RULE_ID)));

        // Act + Assert
        assertThat(sut.inForceSince(List.of(rule("3"))))
                .containsOnlyKeys(RULE_ID)
                .containsValue(FIRST);
    }

    @Test
    void inForceSince_ruleOlderThanTheHistoryOrInactive_isAbsent() {
        // Arrange
        when(periodRepository.findByOriginAndTargetIdInOrderByEffectiveFrom(
                        CommissionRateSource.SALES_CHANNEL, List.of(SHOP_ID)))
                .thenReturn(List.of(channel(CommissionRatePeriod.ORIGIN, "3.00", RULE_ID)));
        var inactive = rule("3");
        inactive.deactivate();

        // Act + Assert
        assertThat(sut.inForceSince(List.of(rule("3")))).isEmpty();
        assertThat(sut.inForceSince(List.of(inactive))).isEmpty();
    }

    private void givenSeller(CommissionRatePeriod... periods) {
        when(periodRepository.findByOriginAndTargetIdOrderByEffectiveFrom(CommissionRateSource.SELLER, SELLER_ID))
                .thenReturn(List.of(periods));
    }

    private void givenChannel(CommissionRatePeriod... periods) {
        when(periodRepository.findByOriginAndTargetIdOrderByEffectiveFrom(CommissionRateSource.SALES_CHANNEL, SHOP_ID))
                .thenReturn(List.of(periods));
    }

    private CommissionRatePeriod savedPeriod() {
        var saved = ArgumentCaptor.forClass(CommissionRatePeriod.class);
        verify(periodRepository).save(saved.capture());
        return saved.getValue();
    }

    private static CommissionRatePeriod seller(LocalDate from, String rate) {
        var terms = CommissionRateTerms.onRevenue(new BigDecimal(rate));
        return CommissionRatePeriod.starting(CommissionRateSource.SELLER, SELLER_ID, from, terms);
    }

    private static CommissionRatePeriod channel(LocalDate from, String rate, UUID ruleId) {
        var terms = new CommissionRateTerms(new BigDecimal(rate), CommissionBase.REVENUE, ruleId);
        return CommissionRatePeriod.starting(CommissionRateSource.SALES_CHANNEL, SHOP_ID, from, terms);
    }

    private static CommissionRatePeriod channelWithoutRule(LocalDate from) {
        return CommissionRatePeriod.starting(
                CommissionRateSource.SALES_CHANNEL, SHOP_ID, from, CommissionRateTerms.NO_RATE);
    }

    private static CommissionRule rule(String rate) {
        var rule = CommissionRule.create(
                new CommissionRuleDetails("Boutique", SHOP_ID, new BigDecimal(rate), CommissionBase.REVENUE));
        ReflectionTestUtils.setField(rule, "id", RULE_ID);
        return rule;
    }
}
