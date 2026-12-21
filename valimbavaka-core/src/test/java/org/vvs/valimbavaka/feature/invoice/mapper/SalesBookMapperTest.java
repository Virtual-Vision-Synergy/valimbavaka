package org.vvs.valimbavaka.feature.invoice.mapper;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mapstruct.factory.Mappers;

/** FAC-06: the files of the sales book print labels, never technical codes. */
class SalesBookMapperTest {

    private final SalesBookMapper sut = Mappers.getMapper(SalesBookMapper.class);

    @ParameterizedTest
    @CsvSource({
        "CASH, Espèces",
        "MVOLA, MVola",
        "ORANGE_MONEY, Orange Money",
        "CARD, Carte",
        "ON_DELIVERY, À la livraison"
    })
    void paymentLabel_knownMethod_returnsItsFrenchLabel(String code, String expected) {
        assertThat(sut.paymentLabel(code)).isEqualTo(expected);
    }

    @Test
    void paymentLabel_unknownCode_isKept() {
        assertThat(sut.paymentLabel("CHEQUE")).isEqualTo("CHEQUE");
    }
}
