package org.vvs.valimbavaka.feature.sale.service.impl;

import java.math.BigDecimal;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.UUID;
import java.util.function.Consumer;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

import org.vvs.valimbavaka.feature.inventory.service.InventoryHoldService;
import org.vvs.valimbavaka.feature.journal.domain.JournalAction;
import org.vvs.valimbavaka.feature.journal.service.JournalService;
import org.vvs.valimbavaka.feature.promotion.service.PromotionService;
import org.vvs.valimbavaka.feature.sale.domain.Sale;
import org.vvs.valimbavaka.feature.sale.domain.SaleCancelledEvent;
import org.vvs.valimbavaka.feature.sale.domain.SaleLine;
import org.vvs.valimbavaka.feature.sale.domain.SalePayments;
import org.vvs.valimbavaka.feature.sale.domain.SaleRecordedEvent;
import org.vvs.valimbavaka.feature.sale.domain.SaleReplay;
import org.vvs.valimbavaka.feature.stock.domain.StockMovementCommand;
import org.vvs.valimbavaka.feature.stock.domain.StockMovementType;
import org.vvs.valimbavaka.feature.stock.service.StockMovementService;
import org.vvs.valimbavaka.shared.operation.OperationStatus;
import org.vvs.valimbavaka.shared.text.FrenchNumbers;

/**
 * Takes the stock of a recorded sale out of the location of its channel (one {@code SALE} movement per line,
 * referencing the sale), counts one use of the promotion that gave its discount (PRO-03), traces the sale in the
 * journal and publishes {@link SaleRecordedEvent}, in the caller's transaction. Refused, both ways, while an inventory
 * counts one of the articles in this location (INV-04).
 */
@Component
class SaleLedger {

    static final String RESOURCE_TYPE = "SALE";

    private static final DateTimeFormatter ENTRY_TIME =
            DateTimeFormatter.ofPattern("dd/MM/yyyy 'à' HH:mm").withZone(ZoneId.of("Indian/Antananarivo"));

    private final InventoryHoldService inventoryHoldService;
    private final StockMovementService stockMovementService;
    private final JournalService journalService;
    private final PromotionService promotionService;
    private final ApplicationEventPublisher events;

    SaleLedger(
            InventoryHoldService inventoryHoldService,
            StockMovementService stockMovementService,
            JournalService journalService,
            PromotionService promotionService,
            ApplicationEventPublisher events) {
        this.inventoryHoldService = inventoryHoldService;
        this.stockMovementService = stockMovementService;
        this.journalService = journalService;
        this.promotionService = promotionService;
        this.events = events;
    }

    void post(Sale sale, String channelLabel) {
        post(sale, channelLabel, promotionService::recordUsage);
    }

    /**
     * {@link #post} of a sale whose discount was agreed beforehand (an order delivered, LIV-03; a sale made during a
     * network cut, VTE-18): the use is counted even if the promotion has reached its limit in the meantime.
     */
    void postAgreed(Sale sale, String channelLabel) {
        post(sale, channelLabel, promotionService::recordAgreedUsage);
    }

    private void post(Sale sale, String channelLabel, Consumer<UUID> usage) {
        requireNotBeingCounted(sale);
        var movements = sale.getLines().stream()
                .map(line -> new StockMovementCommand(
                        line.getArticleId(),
                        sale.getStockLocationId(),
                        StockMovementType.SALE,
                        line.getQuantity().negate(),
                        sale.getId()))
                .toList();
        stockMovementService.recordAll(movements);
        var promotionId = sale.getPromotionId();
        if (promotionId != null) {
            usage.accept(promotionId);
        }
        journalService.record(JournalAction.CREATE, RESOURCE_TYPE, sale.getId(), description(sale, channelLabel));
        events.publishEvent(new SaleRecordedEvent(sale.getId(), sale.getNumber()));
    }

    /**
     * Journals the difference between what the till displayed during the network cut and what the sale is recorded at
     * (VTE-18): the administrator knows where the gap of the closing comes from. Less than 1 Ar is rounding.
     */
    void traceDifference(Sale sale, SaleReplay replay) {
        var displayed = replay.displayedTotal();
        if (displayed == null) {
            return;
        }
        var difference = sale.getTotal().subtract(displayed).abs();
        if (difference.compareTo(BigDecimal.ONE) < 0) {
            return;
        }
        var description = "Vente %s faite sans réseau le %s : %s affichés à la caisse, %s enregistrés, %s d'écart"
                .formatted(
                        sale.getNumber(),
                        ENTRY_TIME.format(replay.enteredAt()),
                        FrenchNumbers.ariary(displayed),
                        FrenchNumbers.ariary(sale.getTotal()),
                        FrenchNumbers.ariary(difference));
        journalService.record(JournalAction.UPDATE, RESOURCE_TYPE, sale.getId(), description);
    }

    /**
     * Undoes {@link #post}: the articles come back into the location they left, as {@code RETURN} movements
     * referencing the sale (a {@code SALE} movement only takes stock out); the use of the promotion is given back
     * (PRO-03); the cancellation, or the reversal of a sale of an earlier day, is journaled and published.
     */
    void unpost(Sale sale, String reason) {
        requireNotBeingCounted(sale);
        var movements = sale.getLines().stream()
                .map(line -> new StockMovementCommand(
                        line.getArticleId(),
                        sale.getStockLocationId(),
                        StockMovementType.RETURN,
                        line.getQuantity(),
                        sale.getId()))
                .toList();
        stockMovementService.recordAll(movements);
        var promotionId = sale.getPromotionId();
        if (promotionId != null) {
            promotionService.releaseUsage(promotionId);
        }
        var reversed = sale.getStatus() == OperationStatus.REVERSED;
        journalService.record(
                reversed ? JournalAction.REVERSE : JournalAction.CANCEL,
                RESOURCE_TYPE,
                sale.getId(),
                "%s de la vente %s : %s"
                        .formatted(reversed ? "Contre-passation" : "Annulation", sale.getNumber(), reason));
        events.publishEvent(new SaleCancelledEvent(sale.getId(), sale.getNumber()));
    }

    private void requireNotBeingCounted(Sale sale) {
        var articleIds = sale.getLines().stream().map(SaleLine::getArticleId).toList();
        inventoryHoldService.requireNotBeingCounted(sale.getStockLocationId(), articleIds);
    }

    /** E.g. {@code Vente VTE-0042 · Boutique · 3 article(s) · 64 000 Ar · Espèces · 1 offert(s)}. */
    private static String description(Sale sale, String channelLabel) {
        var offered =
                sale.getLines().stream().map(SaleLine::getOfferedQuantity).reduce(BigDecimal.ZERO, BigDecimal::add);
        var special = sale.getSpecialDiscountAmount();
        return "Vente %s · %s · %d article(s) · %s · %s%s%s"
                .formatted(
                        sale.getNumber(),
                        channelLabel,
                        sale.getLines().size(),
                        FrenchNumbers.ariary(sale.getTotal()),
                        SalePayments.label(sale.getPayments()),
                        offered.signum() == 0 ? "" : " · %s offert(s)".formatted(FrenchNumbers.number(offered)),
                        special.signum() == 0 ? "" : " · remise spéciale %s".formatted(FrenchNumbers.ariary(special)));
    }
}
