package org.vvs.valimbavaka.feature.commission.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

import org.vvs.valimbavaka.feature.commission.domain.CommissionBase;

/**
 * Read DTO of a commission rule; {@code rate} is a percentage with two decimals. {@code effectiveFrom} is the day since
 * which an active rule applies its rate and base; {@code null} when inactive or in force since the origin.
 */
public record CommissionRuleRDto(
        UUID id,
        String name,
        UUID salesChannelId,
        BigDecimal rate,
        CommissionBase base,
        boolean active,
        @Nullable LocalDate effectiveFrom,
        Instant createdAt,
        Instant updatedAt,
        long version) {}
