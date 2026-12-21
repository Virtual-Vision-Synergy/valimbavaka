package org.vvs.valimbavaka.feature.stock.service;

import java.util.UUID;

import org.vvs.valimbavaka.feature.stock.dto.RestockOrderWDto;

/** Printable documents of the restock orders (STK-05). They write nothing: no order, no reference, no trace. */
public interface RestockOrderDocumentService {

    /**
     * PDF of the order that {@code request} would generate now, marked as a draft with the date of the day. 409 if no
     * requested article is under its threshold.
     */
    RestockOrderFile renderDraft(RestockOrderWDto request);

    /** PDF of a generated order, named after its reference, with its lines as they were frozen. 404 if unknown. */
    RestockOrderFile renderOrder(UUID restockOrderId);
}
