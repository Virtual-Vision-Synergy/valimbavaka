package org.vvs.valimbavaka.feature.withdrawal.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Reason of a cancellation (DEP-02): the only input, the withdrawal comes from the URL. */
public record WithdrawalCancellationWDto(
        @NotBlank(message = "Le motif est obligatoire")
        @Size(max = 200, message = "Le motif ne doit pas dépasser {max} caractères")
        String reason) {}
