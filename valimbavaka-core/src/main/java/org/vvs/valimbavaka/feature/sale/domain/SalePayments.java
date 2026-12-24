package org.vvs.valimbavaka.feature.sale.domain;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.stream.Collectors;

import org.vvs.valimbavaka.core.exception.BusinessException;
import org.vvs.valimbavaka.shared.text.FrenchNumbers;

/**
 * Splits the total of a sale between payment methods (VTE-05). The amounts of the other methods are given; the main
 * one always takes the rest, so the sale is fully paid whatever total the server computes.
 */
public final class SalePayments {

    private static final int DECIMALS = 2;

    private SalePayments() {}

    /**
     * The main method first, with what the others leave, then the others in the order they were given.
     *
     * @throws BusinessException if a method comes twice, an amount is not positive, the payment on delivery is
     *     shared, or the others leave nothing to the main method
     */
    public static List<SalePayment> split(PaymentMethod main, List<SalePayment> others, BigDecimal total) {
        var used = EnumSet.of(main);
        var rest = total;
        for (var other : others) {
            check(main, other, used.add(other.paymentMethod()));
            rest = rest.subtract(other.amount());
        }
        if (!others.isEmpty() && rest.signum() <= 0) {
            var message = "Les autres règlements doivent rester inférieurs au net à payer (%s).";
            throw new BusinessException(message.formatted(FrenchNumbers.ariary(total)));
        }
        var payments = new ArrayList<SalePayment>();
        payments.add(new SalePayment(main, rest));
        others.forEach(other -> payments.add(
                new SalePayment(other.paymentMethod(), other.amount().setScale(DECIMALS, RoundingMode.UNNECESSARY))));
        return payments;
    }

    private static void check(PaymentMethod main, SalePayment other, boolean firstUse) {
        if (!firstUse) {
            throw new BusinessException("Un mode de règlement ne peut figurer qu'une fois dans une vente.");
        }
        if (main == PaymentMethod.ON_DELIVERY || other.paymentMethod() == PaymentMethod.ON_DELIVERY) {
            throw new BusinessException("Le règlement à la livraison ne se partage pas avec un autre mode.");
        }
        if (other.amount().signum() <= 0 || other.amount().stripTrailingZeros().scale() > DECIMALS) {
            throw new BusinessException("La part payée en %s doit être positive, avec 2 décimales au maximum."
                    .formatted(other.paymentMethod().label()));
        }
    }

    /** E.g. {@code Espèces}, or {@code Espèces 50 000 Ar + MVola 30 000 Ar} for a shared payment. */
    public static String label(List<SalePayment> payments) {
        if (payments.size() == 1) {
            return payments.getFirst().paymentMethod().label();
        }
        return payments.stream()
                .map(payment ->
                        "%s %s".formatted(payment.paymentMethod().label(), FrenchNumbers.ariary(payment.amount())))
                .collect(Collectors.joining(" + "));
    }
}
