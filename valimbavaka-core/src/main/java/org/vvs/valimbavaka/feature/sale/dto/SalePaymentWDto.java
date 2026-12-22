package org.vvs.valimbavaka.feature.sale.dto;

import java.math.BigDecimal;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import org.vvs.valimbavaka.feature.sale.domain.PaymentMethod;

/** Part of a sale paid with another method than the main one (VTE-05). */
public record SalePaymentWDto(
        @NotNull(message = "Le mode de règlement est obligatoire")
        PaymentMethod paymentMethod,

        @NotNull(message = "Le montant est obligatoire")
        @Positive(message = "Le montant doit être supérieur à zéro")
        @Digits(integer = 17, fraction = 2, message = "Le montant compte 2 décimales au maximum")
        BigDecimal amount) {}
