package org.vvs.valimbavaka.feature.stock.service;

import java.util.UUID;

import org.vvs.valimbavaka.feature.stock.dto.SupplierReceiptCorrectionWDto;
import org.vvs.valimbavaka.feature.stock.dto.SupplierReceiptRDto;

/** Correction of one line of a supplier receipt (STK-07), when reversing the whole receipt is too much. */
public interface SupplierReceiptCorrectionService {

    /**
     * Replaces the quantity and the cost of the line, moves only the difference of quantity ({@code RECEIPT}, negative
     * when too much was entered) in the given location, the one of the receipt by default, and traces the values before
     * and after with the reason. 404 if the receipt or the article is unknown, 409 if the receipt is reversed or if the
     * location no longer holds the difference, 422 if nothing changes.
     */
    SupplierReceiptRDto correct(UUID receiptId, SupplierReceiptCorrectionWDto request);
}
