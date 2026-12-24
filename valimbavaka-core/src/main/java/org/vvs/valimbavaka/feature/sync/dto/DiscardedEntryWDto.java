package org.vvs.valimbavaka.feature.sync.dto;

import java.time.Instant;
import java.util.UUID;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import org.jspecify.annotations.Nullable;

import io.swagger.v3.oas.annotations.media.Schema;

/** Saisie abandonnée sur un poste ; le serveur ne l'a jamais enregistrée, il en garde seulement la trace. */
@Schema(description = "Entry given up on a device before the server recorded it")
public record DiscardedEntryWDto(
        @Schema(description = "Idempotency key of the entry") @NotNull
        UUID entryKey,

        @Schema(description = "When it was entered", example = "2026-12-23T15:42:00Z") @NotNull
        Instant enteredAt,

        @Schema(description = "What it was", example = "Vente : 2 × Savon coco, 24 000 Ar") @NotBlank @Size(max = 250)
        String summary,

        @Schema(description = "Who entered it", example = "Hanta Rabe") @Nullable @Size(max = 100)
        String enteredBy) {}
