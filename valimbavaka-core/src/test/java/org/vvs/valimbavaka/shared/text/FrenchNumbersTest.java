package org.vvs.valimbavaka.shared.text;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class FrenchNumbersTest {

    @ParameterizedTest
    @CsvSource(
            delimiter = '|',
            value = {
                "17000.00 | 17 000 Ar",
                "0 | 0 Ar",
                "425 | 425 Ar",
                "2500000.5 | 2 500 000,50 Ar",
                "3120.555 | 3 120,56 Ar",
                "-1500 | -1 500 Ar"
            })
    void ariary_anyAmount_isWrittenTheFrenchWay(BigDecimal amount, String expected) {
        assertThat(FrenchNumbers.ariary(amount)).isEqualTo(expected);
    }

    @ParameterizedTest
    @CsvSource(
            delimiter = '|',
            value = {"1.965 | 1,965", "4.000 | 4", "1250.000 | 1 250", "0.5 | 0,5", "-0.015 | -0,015", "0E-3 | 0"})
    void number_anyQuantity_hasADecimalCommaAndNoUselessZero(BigDecimal value, String expected) {
        assertThat(FrenchNumbers.number(value)).isEqualTo(expected);
    }
}
