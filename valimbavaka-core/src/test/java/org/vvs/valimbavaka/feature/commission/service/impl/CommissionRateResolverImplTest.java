package org.vvs.valimbavaka.feature.commission.service.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.ObjectProvider;

import org.vvs.valimbavaka.feature.commission.domain.CommissionBase;
import org.vvs.valimbavaka.feature.commission.domain.CommissionRateSource;
import org.vvs.valimbavaka.feature.commission.domain.CommissionRateTerms;
import org.vvs.valimbavaka.feature.commission.service.SalonServiceCommissionRates;
import org.vvs.valimbavaka.feature.user.domain.RoleName;
import org.vvs.valimbavaka.feature.user.dto.RoleRDto;
import org.vvs.valimbavaka.feature.user.dto.UserRDto;
import org.vvs.valimbavaka.feature.user.service.UserService;

/** PO decision of 07/11/2026: salon service rate, otherwise channel rule, otherwise seller rate; never added up. */
@ExtendWith(MockitoExtension.class)
class CommissionRateResolverImplTest {

    private static final UUID SELLER_ID = UUID.randomUUID();
    private static final UUID SHOP_ID = UUID.randomUUID();
    private static final UUID SERVICE_ID = UUID.randomUUID();
    private static final UUID RULE_ID = UUID.randomUUID();
    private static final LocalDate DAY = LocalDate.of(2026, 12, 1);

    @Mock
    private CommissionRateHistory rateHistory;

    @Mock
    private UserService userService;

    @Mock
    private ObjectProvider<SalonServiceCommissionRates> salonServiceRatesProvider;

    @Mock
    private SalonServiceCommissionRates salonServiceRates;

    private CommissionRateResolverImpl sut;

    @BeforeEach
    void setUp() {
        sut = new CommissionRateResolverImpl(rateHistory, userService, salonServiceRatesProvider);
    }

    @Test
    void resolve_salonServiceWithRate_returnsServiceRateWithoutReadingChannelOrSeller() {
        // Arrange
        when(salonServiceRatesProvider.getIfAvailable()).thenReturn(salonServiceRates);
        when(salonServiceRates.findRate(SERVICE_ID)).thenReturn(Optional.of(new BigDecimal("10.00")));

        // Act
        var result = sut.resolve(SELLER_ID, SHOP_ID, SERVICE_ID, DAY);

        // Assert
        assertThat(result.rate()).isEqualByComparingTo("10.00");
        assertThat(result.source()).isEqualTo(CommissionRateSource.SALON_SERVICE);
        assertThat(result.base()).isEqualTo(CommissionBase.REVENUE);
        assertThat(result.ruleId()).isNull();
        verify(rateHistory, never()).inForce(eq(CommissionRateSource.SALES_CHANNEL), any(), any());
        verifyNoInteractions(userService);
    }

    @Test
    void resolve_salonServiceWithoutProvider_fallsBackToChannelRule() {
        // Arrange
        when(salonServiceRatesProvider.getIfAvailable()).thenReturn(null);
        givenInForce(CommissionRateSource.SALES_CHANNEL, SHOP_ID, shopRule());

        // Act
        var result = sut.resolve(SELLER_ID, SHOP_ID, SERVICE_ID, DAY);

        // Assert
        assertThat(result.rate()).isEqualByComparingTo("3.00");
        assertThat(result.source()).isEqualTo(CommissionRateSource.SALES_CHANNEL);
        verifyNoInteractions(userService);
    }

    @Test
    void resolve_salonServiceWithoutRate_fallsBackToChannelRule() {
        // Arrange
        when(salonServiceRatesProvider.getIfAvailable()).thenReturn(salonServiceRates);
        when(salonServiceRates.findRate(SERVICE_ID)).thenReturn(Optional.empty());
        givenInForce(CommissionRateSource.SALES_CHANNEL, SHOP_ID, shopRule());

        // Act
        var result = sut.resolve(SELLER_ID, SHOP_ID, SERVICE_ID, DAY);

        // Assert
        assertThat(result.source()).isEqualTo(CommissionRateSource.SALES_CHANNEL);
    }

    @Test
    void resolve_activeChannelRule_winsOverSellerRateWithTheRuleBase() {
        // Arrange
        givenInForce(CommissionRateSource.SALES_CHANNEL, SHOP_ID, shopRule());

        // Act
        var result = sut.resolve(SELLER_ID, SHOP_ID, null, DAY);

        // Assert
        assertThat(result.rate()).isEqualByComparingTo("3.00");
        assertThat(result.base()).isEqualTo(CommissionBase.MARGIN);
        assertThat(result.source()).isEqualTo(CommissionRateSource.SALES_CHANNEL);
        verifyNoInteractions(userService, salonServiceRatesProvider);
    }

    @Test
    void resolve_noChannelRule_returnsSellerRate() {
        // Arrange
        givenInForce(CommissionRateSource.SALES_CHANNEL, SHOP_ID, CommissionRateTerms.NO_RATE);
        when(userService.getUserById(SELLER_ID)).thenReturn(user(new BigDecimal("5.00")));

        // Act
        var result = sut.resolve(SELLER_ID, SHOP_ID, null, DAY);

        // Assert
        assertThat(result.rate()).isEqualByComparingTo("5.00");
        assertThat(result.base()).isEqualTo(CommissionBase.REVENUE);
        assertThat(result.source()).isEqualTo(CommissionRateSource.SELLER);
        assertThat(result.ruleId()).isNull();
    }

    @Test
    void resolve_noLevelGivesARate_returnsZeroWithSourceNone() {
        // Arrange
        givenInForce(CommissionRateSource.SALES_CHANNEL, SHOP_ID, CommissionRateTerms.NO_RATE);
        when(userService.getUserById(SELLER_ID)).thenReturn(user(null));

        // Act
        var result = sut.resolve(SELLER_ID, SHOP_ID, null, DAY);

        // Assert
        assertThat(result.rate()).isEqualByComparingTo("0");
        assertThat(result.source()).isEqualTo(CommissionRateSource.NONE);
    }

    @Test
    void resolve_datedSellerRate_winsOverHerCurrentRate() {
        // Arrange : 5 % ce jour-là, quel que soit le taux actuel de la fiche
        givenInForce(CommissionRateSource.SELLER, SELLER_ID, CommissionRateTerms.onRevenue(new BigDecimal("5")));

        // Act
        var result = sut.resolve(SELLER_ID, SHOP_ID, null, DAY);

        // Assert
        assertThat(result.rate()).isEqualByComparingTo("5.00");
        assertThat(result.source()).isEqualTo(CommissionRateSource.SELLER);
        verifyNoInteractions(userService);
    }

    @Test
    void resolve_serviceWithoutRateThatDay_ignoresItsCurrentRate() {
        // Arrange : le service n'avait pas de taux ce jour-là, il en a un aujourd'hui
        givenInForce(CommissionRateSource.SALON_SERVICE, SERVICE_ID, CommissionRateTerms.NO_RATE);
        givenInForce(CommissionRateSource.SALES_CHANNEL, SHOP_ID, shopRule());

        // Act
        var result = sut.resolve(SELLER_ID, SHOP_ID, SERVICE_ID, DAY);

        // Assert
        assertThat(result.source()).isEqualTo(CommissionRateSource.SALES_CHANNEL);
        verifyNoInteractions(salonServiceRatesProvider);
    }

    private void givenInForce(CommissionRateSource origin, UUID targetId, CommissionRateTerms terms) {
        lenient().when(rateHistory.inForce(origin, targetId, DAY)).thenReturn(Optional.of(terms));
    }

    private static CommissionRateTerms shopRule() {
        return new CommissionRateTerms(new BigDecimal("3.00"), CommissionBase.MARGIN, RULE_ID);
    }

    private static UserRDto user(BigDecimal commissionRate) {
        var role = new RoleRDto(UUID.randomUUID(), RoleName.SELLER, "Vendeuse");
        var now = Instant.now();
        return new UserRDto(
                SELLER_ID,
                "miora@valimbavaka.mg",
                "Miora",
                "Andriamasy",
                role,
                SHOP_ID,
                commissionRate,
                null,
                true,
                false,
                now,
                now);
    }
}
