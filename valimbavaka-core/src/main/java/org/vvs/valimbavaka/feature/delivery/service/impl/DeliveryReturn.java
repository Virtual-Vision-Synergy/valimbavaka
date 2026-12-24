package org.vvs.valimbavaka.feature.delivery.service.impl;

import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Component;

import org.vvs.valimbavaka.feature.delivery.domain.DeliveryGoodsReturn;
import org.vvs.valimbavaka.feature.delivery.domain.DeliveryGoodsReturn.Extent;
import org.vvs.valimbavaka.feature.delivery.domain.DeliveryOrder;
import org.vvs.valimbavaka.feature.delivery.domain.DeliveryOrderLine;
import org.vvs.valimbavaka.feature.referential.service.ReferentialService;
import org.vvs.valimbavaka.feature.stock.service.StockService;
import org.vvs.valimbavaka.feature.transfer.domain.TransferCommand;
import org.vvs.valimbavaka.feature.transfer.domain.TransferLineCommand;
import org.vvs.valimbavaka.feature.transfer.domain.TransferOrigin;
import org.vvs.valimbavaka.feature.transfer.dto.TransferRDto;
import org.vvs.valimbavaka.feature.transfer.service.TransferService;

/**
 * Brings the articles of a failed or cancelled order back to stock (LIV-04, LIV-09): a stock return (TRF-03,
 * {@code RET-…}) from the delivery location, where the morning transfers put them, to the warehouse. Only what the
 * delivery location holds comes back, so that an order whose articles never left is not refused.
 */
@Component
class DeliveryReturn {

    static final String FROM_LOCATION = "DELIVERY";
    static final String TO_LOCATION = "WAREHOUSE";

    private final TransferService transferService;
    private final StockService stockService;
    private final ReferentialService referentialService;

    DeliveryReturn(TransferService transferService, StockService stockService, ReferentialService referentialService) {
        this.transferService = transferService;
        this.stockService = stockService;
        this.referentialService = referentialService;
    }

    /** @return the recorded stock return and what it covers; no transfer if the delivery location holds nothing */
    DeliveryGoodsReturn record(DeliveryOrder order) {
        var ordered = order.getLines().stream()
                .map(line -> new TransferLineCommand(line.getArticleId(), line.getQuantity()))
                .toList();
        var held = heldLines(order);
        if (held.isEmpty()) {
            return new DeliveryGoodsReturn(null, Extent.NOTHING_HELD);
        }
        var leg = new Leg(TransferOrigin.RETURN, FROM_LOCATION, TO_LOCATION);
        var transferId = transfer(held, leg, "Retour de la livraison non aboutie " + order.getNumber());
        return new DeliveryGoodsReturn(transferId, held.equals(ordered) ? Extent.COMPLETE : Extent.PARTIAL);
    }

    /**
     * Undo of a failure (LIV-05): the articles that came back go again from the warehouse to the delivery location, as
     * a transfer that cancels the return (a recorded transfer is never deleted); nothing if nothing came back, 409 if
     * the warehouse no longer holds them.
     */
    void undoReturn(DeliveryOrder order) {
        var returnTransferId = order.getReturnTransferId();
        if (returnTransferId == null) {
            return;
        }
        var lines = transferService.getTransfersByIds(List.of(returnTransferId)).stream()
                .map(TransferRDto::lines)
                .flatMap(List::stream)
                .map(line -> new TransferLineCommand(line.articleId(), line.quantity()))
                .toList();
        var leg = new Leg(TransferOrigin.MANUAL, TO_LOCATION, FROM_LOCATION);
        transfer(lines, leg, "Annulation du retour de la livraison " + order.getNumber());
    }

    /** Lines of the order, limited to the quantities the delivery location holds. */
    private List<TransferLineCommand> heldLines(DeliveryOrder order) {
        var locationId = referentialService.requireActiveStockLocationId(FROM_LOCATION);
        var articleIds =
                order.getLines().stream().map(DeliveryOrderLine::getArticleId).toList();
        var quantities = stockService.getQuantities(locationId, articleIds);
        return order.getLines().stream()
                .filter(line -> quantities.containsKey(line.getArticleId()))
                .map(line -> new TransferLineCommand(
                        line.getArticleId(), line.getQuantity().min(quantities.get(line.getArticleId()))))
                .filter(line -> line.quantity().signum() > 0)
                .toList();
    }

    private UUID transfer(List<TransferLineCommand> lines, Leg leg, String note) {
        var command = new TransferCommand(
                leg.origin(),
                referentialService.requireActiveStockLocationId(leg.from()),
                referentialService.requireActiveStockLocationId(leg.to()),
                lines,
                note);
        return transferService.record(command).id();
    }

    /** Kind of transfer and the codes of the locations it leaves and reaches. */
    private record Leg(TransferOrigin origin, String from, String to) {}
}
