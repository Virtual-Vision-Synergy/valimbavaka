package org.vvs.valimbavaka.feature.sale.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import org.vvs.valimbavaka.core.exception.BusinessException;

/** VTE-05: a sale of 80 000 Ar paid with one or several methods. */
class SalePaymentsTest {

    private static final BigDecimal TOTAL = new BigDecimal("80000.00");

    @Test
    void split_noOtherMethod_theMainOnePaysTheTotal() {
        assertThat(SalePayments.split(PaymentMethod.CARD, List.of(), TOTAL))
                .containsExactly(new SalePayment(PaymentMethod.CARD, TOTAL));
    }

    @Test
    void split_twoOtherMethods_theMainOneTakesTheRest() {
        // Arrange
        var others = List.of(part(PaymentMethod.MVOLA, "30000"), part(PaymentMethod.CARD, "10000.5"));

        // Act
        var payments = SalePayments.split(PaymentMethod.CASH, others, TOTAL);

        // Assert
        assertThat(payments)
                .containsExactly(
                        part(PaymentMethod.CASH, "39999.50"),
                        part(PaymentMethod.MVOLA, "30000.00"),
                        part(PaymentMethod.CARD, "10000.50"));
    }

    @Test
    void split_freeSaleWithOneMethod_paysZero() {
        assertThat(SalePayments.split(PaymentMethod.CASH, List.of(), BigDecimal.ZERO))
                .containsExactly(part(PaymentMethod.CASH, "0"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"80000", "80000.01", "0", "-5", "10.005"})
    void split_partThatLeavesNothingOrIsNotAnAmount_isRefused(String amount) {
        // Arrange
        var others = List.of(part(PaymentMethod.MVOLA, amount));

        // Act + Assert
        assertThatThrownBy(() -> SalePayments.split(PaymentMethod.CASH, others, TOTAL))
                .isInstanceOf(BusinessException.class);
    }

    @Test
    void split_methodGivenTwice_isRefused() {
        // Arrange
        var others = List.of(part(PaymentMethod.CASH, "10"));

        // Act + Assert
        assertThatThrownBy(() -> SalePayments.split(PaymentMethod.CASH, others, TOTAL))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("qu'une fois");
    }

    @Test
    void split_paymentOnDelivery_isNeverShared() {
        // Arrange
        var cash = List.of(part(PaymentMethod.CASH, "10"));
        var onDelivery = List.of(part(PaymentMethod.ON_DELIVERY, "10"));

        // Act + Assert
        assertThatThrownBy(() -> SalePayments.split(PaymentMethod.ON_DELIVERY, cash, TOTAL))
                .hasMessageContaining("à la livraison");
        assertThatThrownBy(() -> SalePayments.split(PaymentMethod.CASH, onDelivery, TOTAL))
                .hasMessageContaining("à la livraison");
    }

    @Test
    void label_oneOrSeveralMethods_addsTheAmountsOnlyWhenShared() {
        assertThat(SalePayments.label(List.of(part(PaymentMethod.CASH, "80000.00"))))
                .isEqualTo("Espèces");
        assertThat(SalePayments.label(
                        List.of(part(PaymentMethod.CASH, "50000.00"), part(PaymentMethod.MVOLA, "30000.00"))))
                .isEqualTo("Espèces 50000.00 Ar + MVola 30000.00 Ar");
    }

    private static SalePayment part(PaymentMethod method, String amount) {
        return new SalePayment(method, new BigDecimal(amount));
    }
}
