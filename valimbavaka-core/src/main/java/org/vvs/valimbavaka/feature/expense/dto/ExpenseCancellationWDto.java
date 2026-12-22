package org.vvs.valimbavaka.feature.expense.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Reason of a cancellation (DEP-01): the only input, the expense comes from the URL. */
public record ExpenseCancellationWDto(
        @NotBlank(message = "Le motif est obligatoire")
        @Size(max = 200, message = "Le motif ne doit pas dépasser {max} caractères")
        String reason) {}
