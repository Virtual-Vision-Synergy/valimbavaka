package org.vvs.valimbavaka.feature.shooting.dto;

import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Return of a shooting exit, article by article (SRV-05); an article that is not listed stays out. */
public record ShootingReturnWDto(
        @NotEmpty(message = "Indiquez au moins un article")
        @Size(max = 50, message = "Une sortie compte {max} articles au maximum")
        List<@Valid @NotNull ShootingReturnItemWDto> items) {}
