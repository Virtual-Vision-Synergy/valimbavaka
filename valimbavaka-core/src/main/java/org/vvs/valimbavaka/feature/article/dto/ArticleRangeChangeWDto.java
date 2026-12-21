package org.vvs.valimbavaka.feature.article.dto;

import java.util.List;
import java.util.UUID;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Moves several finished products to another range (ART-05), all or nothing. */
public record ArticleRangeChangeWDto(
        @NotEmpty(message = "Choisissez au moins un article")
        @Size(max = 100, message = "Au plus {max} articles à la fois")
        List<@NotNull(message = "Identifiant d'article manquant") UUID> articleIds,

        @NotNull(message = "La gamme est obligatoire") UUID rangeId) {}
