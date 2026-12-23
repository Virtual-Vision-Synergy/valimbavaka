package org.vvs.valimbavaka.feature.supplier.dto;

import java.util.UUID;

/** Active supplier offered when recording a receipt (STK-06): the name only, never the contact details or notes. */
public record SupplierNameRDto(UUID id, String name) {}
