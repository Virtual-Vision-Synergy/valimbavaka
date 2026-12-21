package org.vvs.valimbavaka.feature.dayclosing.dto;

import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Cash counts of today's closing (JR-06): the locations are saved together, or none is. */
public record ClosingCashWDto(
        @NotEmpty(message = "Au moins un montant compté est obligatoire")
        @Size(max = 20, message = "Le comptage de caisse accepte {max} emplacements au maximum")
        @Valid
        List<@NotNull(message = "Une ligne vide n'est pas acceptée") ClosingCashCountWDto> counts) {}
