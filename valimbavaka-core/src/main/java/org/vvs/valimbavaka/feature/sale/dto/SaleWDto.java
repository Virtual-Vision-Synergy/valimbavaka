package org.vvs.valimbavaka.feature.sale.dto;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import org.jspecify.annotations.Nullable;

import org.vvs.valimbavaka.feature.sale.domain.PaymentMethod;

/**
 * Sale entered at the counter (VTE-01). Number, day, stock location, prices, totals, discount and status are set by
 * the server; {@code promoCode} (VTE-04) is only a request: the server checks it and computes the discount.
 * {@code specialDiscount} (VTE-14) is taken off by hand, in ariary: 403 without the {@code sales.offer} permission.
 * {@code otherPayments} (VTE-05) are the amounts paid with other methods: {@code paymentMethod} takes the rest.
 * {@code displayedTotal} (VTE-18) is what the till displayed: never used to price the sale, only to trace a difference
 * when the sale was made during a network cut.
 */
public record SaleWDto(
        @NotNull(message = "Le canal de vente est obligatoire")
        UUID salesChannelId,

        @NotNull(message = "La vendeuse est obligatoire") UUID sellerId,

        @NotNull(message = "Le mode de règlement est obligatoire")
        PaymentMethod paymentMethod,

        @NotEmpty(message = "La vente doit compter au moins un article")
        @Size(max = 100, message = "Une vente compte {max} lignes au maximum")
        @Valid
        List<@NotNull(message = "Une ligne vide n'est pas acceptée") SaleLineWDto> lines,

        @Pattern(regexp = "^\\s*[A-Za-z0-9]{3,12}\\s*$|^\\s*$", message = "Le code compte 3 à 12 lettres ou chiffres")
        @Nullable
        String promoCode,

        @DecimalMin(value = "0", inclusive = false, message = "La remise spéciale doit être supérieure à zéro")
        @Digits(
                integer = 15,
                fraction = 2,
                message = "La remise spéciale accepte 15 chiffres et 2 décimales au maximum")
        @Nullable
        BigDecimal specialDiscount,

        @Size(max = 3, message = "Une vente compte {max} autres modes de règlement au maximum") @Valid @Nullable
        List<@NotNull(message = "Un règlement vide n'est pas accepté") SalePaymentWDto> otherPayments,

        @DecimalMin(value = "0", message = "Le total affiché ne peut pas être négatif")
        @Digits(integer = 15, fraction = 2, message = "Le total affiché accepte 15 chiffres et 2 décimales au maximum")
        @Nullable
        BigDecimal displayedTotal) {

    /** Without special discount nor displayed total. */
    public SaleWDto(
            UUID salesChannelId,
            UUID sellerId,
            PaymentMethod paymentMethod,
            List<SaleLineWDto> lines,
            @Nullable String promoCode,
            @Nullable List<SalePaymentWDto> otherPayments) {
        this(salesChannelId, sellerId, paymentMethod, lines, promoCode, null, otherPayments, null);
    }
}
