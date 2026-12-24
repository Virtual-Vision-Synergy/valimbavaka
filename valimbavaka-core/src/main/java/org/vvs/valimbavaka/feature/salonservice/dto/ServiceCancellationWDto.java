package org.vvs.valimbavaka.feature.salonservice.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Reason of a cancellation (SRV-05): the only input, the performed service comes from the URL. */
public record ServiceCancellationWDto(
        @NotBlank(message = "Le motif est obligatoire")
        @Size(max = 200, message = "Le motif ne doit pas dépasser {max} caractères")
        String reason) {}
