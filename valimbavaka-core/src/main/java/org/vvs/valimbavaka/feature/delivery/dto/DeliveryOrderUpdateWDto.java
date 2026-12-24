package org.vvs.valimbavaka.feature.delivery.dto;

import java.time.LocalDate;
import java.util.UUID;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import org.jspecify.annotations.Nullable;

/**
 * What the administrator may change on an order that has not left yet (LIV-09). The articles, prices, status and
 * position in the round are not part of it: sent in the body, they are ignored. {@code version} is the version read
 * by the client; 409 if the order changed since.
 */
public record DeliveryOrderUpdateWDto(
        @NotNull(message = "Le livreur est obligatoire") UUID driverId,

        @NotNull(message = "La date de livraison est obligatoire")
        LocalDate scheduledDate,

        @NotBlank(message = "Le téléphone du client est obligatoire")
        @Pattern(
                regexp = "^\\s*\\+?[0-9][0-9 .-]{6,24}\\s*$",
                message = "Le téléphone accepte des chiffres, des espaces et un + initial (7 chiffres au moins)")
        String customerPhone,

        @NotBlank(message = "L'adresse de livraison est obligatoire")
        @Size(max = 255, message = "L'adresse ne doit pas dépasser {max} caractères")
        String address,

        @Size(max = 80, message = "Le quartier ne doit pas dépasser {max} caractères") @Nullable
        String district,

        @Nullable Long version) {}
