package org.vvs.valimbavaka.feature.dayclosing.domain;

import java.math.BigDecimal;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

/** Cash prepared by a closing and received for another amount (DEP-04); {@code number} is the one of the withdrawal. */
public record HandOver(
        UUID withdrawalId,
        String number,
        UUID locationId,
        BigDecimal prepared,
        BigDecimal received,
        @Nullable UUID preparedBy) {}
