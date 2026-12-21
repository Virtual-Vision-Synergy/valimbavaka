package org.vvs.valimbavaka.feature.sale.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.List;

import org.junit.jupiter.api.Test;

class DiscountAllocationTest {

    @Test
    void split_unevenDivision_partsAddUpExactlyToTheDiscount() {
        // Arrange : 100 Ar over three equal lines
        var weights = List.of(new BigDecimal("10"), new BigDecimal("10"), new BigDecimal("10"));

        // Act
        var parts = DiscountAllocation.split(new BigDecimal("100"), weights);

        // Assert
        assertThat(parts).containsExactly(new BigDecimal("33.33"), new BigDecimal("33.34"), new BigDecimal("33.33"));
    }

    @Test
    void split_zeroWeight_getsNothing() {
        // Act
        var parts = DiscountAllocation.split(new BigDecimal("500"), List.of(BigDecimal.ZERO, new BigDecimal("8500")));

        // Assert
        assertThat(parts).containsExactly(new BigDecimal("0.00"), new BigDecimal("500.00"));
    }

    @Test
    void split_noWeightAtAll_isZeroEverywhere() {
        // Act
        var parts = DiscountAllocation.split(BigDecimal.ZERO, List.of(BigDecimal.ZERO));

        // Assert
        assertThat(parts).containsExactly(new BigDecimal("0.00"));
    }
}
