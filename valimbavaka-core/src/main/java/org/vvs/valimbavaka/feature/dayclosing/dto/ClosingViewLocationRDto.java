package org.vvs.valimbavaka.feature.dayclosing.dto;

import java.util.List;
import java.util.UUID;

/** One location of the closing (store, delivery, salon) with its lines, by name. */
public record ClosingViewLocationRDto(UUID locationId, String code, String label, List<ClosingViewLineRDto> lines) {}
