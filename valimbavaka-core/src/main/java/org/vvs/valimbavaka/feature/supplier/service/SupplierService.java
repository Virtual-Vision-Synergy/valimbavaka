package org.vvs.valimbavaka.feature.supplier.service;

import java.util.Collection;
import java.util.Map;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

import org.vvs.valimbavaka.feature.supplier.domain.SupplierType;
import org.vvs.valimbavaka.feature.supplier.dto.SupplierLeadTimeRDto;
import org.vvs.valimbavaka.feature.supplier.dto.SupplierNameRDto;
import org.vvs.valimbavaka.feature.supplier.dto.SupplierRDto;
import org.vvs.valimbavaka.feature.supplier.dto.SupplierWDto;
import org.vvs.valimbavaka.shared.dto.PageQuery;
import org.vvs.valimbavaka.shared.dto.PageResponse;

public interface SupplierService {

    PageResponse<SupplierRDto> getSuppliers(PageQuery query, @Nullable SupplierType type, @Nullable Boolean active);

    /** Names of the active suppliers, for the staff who record receipts without access to the supplier sheets. */
    PageResponse<SupplierNameRDto> getActiveSupplierNames(PageQuery query);

    SupplierRDto getSupplierById(UUID supplierId);

    SupplierRDto createSupplier(SupplierWDto request);

    SupplierRDto updateSupplier(UUID supplierId, SupplierWDto request);

    /** Activates or deactivates a supplier (idempotent: no trace if the state is already the requested one). */
    SupplierRDto setActive(UUID supplierId, boolean active);

    /** True if the supplier exists and is active (reference check for the other features, e.g. articles). */
    boolean isActiveSupplier(UUID supplierId);

    /**
     * Lead times of the given suppliers, by identifier (FRS-04), whatever their status: an unknown identifier is
     * simply absent from the map.
     */
    Map<UUID, SupplierLeadTimeRDto> getLeadTimes(Collection<UUID> supplierIds);
}
