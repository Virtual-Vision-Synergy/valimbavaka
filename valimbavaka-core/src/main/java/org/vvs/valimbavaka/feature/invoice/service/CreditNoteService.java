package org.vvs.valimbavaka.feature.invoice.service;

import java.util.UUID;

import org.vvs.valimbavaka.feature.invoice.dto.CreditNoteRDto;

/**
 * Credit notes (FAC-04): the only way to undo an issued invoice, which is never modified nor deleted. A credit note
 * counts on the opened business day, never on a closed one, is numbered {@code AV-<year of that day>-<NNNN>} without
 * gap, carries a reason, puts the invoice in the {@code REVERSED} status and, with it, undoes the sale (the articles
 * come back into stock).
 */
public interface CreditNoteService {

    /**
     * Issues the credit note of an invoice on request of the administrator, for a reason (required, stripped).
     * Undoes the sale through {@code SaleService.reverse} in the same transaction (stock, promotion, journal) and
     * journals the reversal of the invoice ({@code REVERSE}). The day of the sale may be closed: it does not change.
     * A sale that was already cancelled (hot cancellation before FAC-04) is not undone a second time. 404 if the
     * invoice is unknown; 409 if it is no longer {@code VALIDATED} (already credited), or if no day is opened today.
     */
    CreditNoteRDto issue(UUID invoiceId, String reason);

    /**
     * Issues the credit note of the invoice of a sale that has just been cancelled elsewhere (undo of a delivery,
     * LIV-05), with a standard reason. Does nothing if the sale has no invoice (sold before FAC-01) or if the invoice
     * is no longer {@code VALIDATED} (credit note already issued by {@link #issue}). Must be called in the transaction
     * of the cancellation.
     */
    void issueForCancelledSale(UUID saleId);

    /** The credit note of an invoice (same 404 rules as the invoice itself; 404 if it has none). */
    CreditNoteRDto getCreditNoteByInvoiceId(UUID invoiceId);
}
