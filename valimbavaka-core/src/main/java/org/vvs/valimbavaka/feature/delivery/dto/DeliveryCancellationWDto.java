package org.vvs.valimbavaka.feature.delivery.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import org.jspecify.annotations.Nullable;

/**
 * Cancellation of an order that has not left yet (LIV-09). {@code goodsLeft} is true when the articles were already
 * moved to the delivery location: they go back to the warehouse; otherwise the stock does not move.
 */
public record DeliveryCancellationWDto(
        @NotBlank(message = "Le motif de l'annulation est obligatoire")
        @Size(max = 280, message = "Le motif ne doit pas dépasser {max} caractères")
        String reason,

        @Nullable Boolean goodsLeft) {}
