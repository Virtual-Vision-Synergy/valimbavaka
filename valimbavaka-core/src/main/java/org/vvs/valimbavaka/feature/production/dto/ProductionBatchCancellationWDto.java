package org.vvs.valimbavaka.feature.production.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Reason of the cancellation of a completed batch (STK-07), written in the journal. */
public record ProductionBatchCancellationWDto(
        @NotBlank(message = "Le motif est obligatoire")
        @Size(max = 500, message = "Le motif ne doit pas dépasser {max} caractères")
        String reason) {}
