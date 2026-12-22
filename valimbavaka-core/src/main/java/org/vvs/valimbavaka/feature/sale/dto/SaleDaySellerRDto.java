package org.vvs.valimbavaka.feature.sale.dto;

import java.util.UUID;

/** Seller credited with at least one sale of the day (VTE-07): the choices of the seller filter. */
public record SaleDaySellerRDto(UUID id, String name) {}
