package org.vvs.valimbavaka.feature.stock.service.impl;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import org.vvs.valimbavaka.core.exception.NotFoundException;
import org.vvs.valimbavaka.feature.article.service.ArticleService;
import org.vvs.valimbavaka.feature.journal.domain.JournalAction;
import org.vvs.valimbavaka.feature.journal.service.JournalService;
import org.vvs.valimbavaka.feature.stock.domain.StockMovementCommand;
import org.vvs.valimbavaka.feature.stock.domain.StockMovementType;
import org.vvs.valimbavaka.feature.stock.domain.SupplierReceipt;
import org.vvs.valimbavaka.feature.stock.domain.SupplierReceiptLine;
import org.vvs.valimbavaka.feature.stock.dto.SupplierReceiptCorrectionWDto;
import org.vvs.valimbavaka.feature.stock.dto.SupplierReceiptRDto;
import org.vvs.valimbavaka.feature.stock.repository.SupplierReceiptRepository;
import org.vvs.valimbavaka.feature.stock.service.CountedStockGuard;
import org.vvs.valimbavaka.feature.stock.service.StockMovementService;
import org.vvs.valimbavaka.feature.stock.service.SupplierReceiptCorrectionService;
import org.vvs.valimbavaka.shared.text.FrenchNumbers;

@Service
@Transactional(readOnly = true)
public class SupplierReceiptCorrectionServiceImpl implements SupplierReceiptCorrectionService {

    private final SupplierReceiptRepository supplierReceiptRepository;
    private final ArticleService articleService;
    private final StockMovementService stockMovementService;
    private final CountedStockGuard countedStockGuard;
    private final ReceiptViews receiptViews;
    private final JournalService journalService;

    SupplierReceiptCorrectionServiceImpl(
            SupplierReceiptRepository supplierReceiptRepository,
            ArticleService articleService,
            StockMovementService stockMovementService,
            CountedStockGuard countedStockGuard,
            ReceiptViews receiptViews,
            JournalService journalService) {
        this.supplierReceiptRepository = supplierReceiptRepository;
        this.articleService = articleService;
        this.stockMovementService = stockMovementService;
        this.countedStockGuard = countedStockGuard;
        this.receiptViews = receiptViews;
        this.journalService = journalService;
    }

    @Override
    @Transactional
    public SupplierReceiptRDto correct(UUID receiptId, SupplierReceiptCorrectionWDto request) {
        var receipt = supplierReceiptRepository
                .findById(receiptId)
                .orElseThrow(() -> new NotFoundException("Réception fournisseur introuvable : " + receiptId));
        var before = receipt.correct(request.articleId(), request.quantity(), request.unitCost());
        articleService.getArticleById(request.articleId()).requireValidQuantity(request.quantity());
        move(receipt, request, request.quantity().subtract(before.getQuantity()));
        var saved = supplierReceiptRepository.save(receipt);
        journalService.record(
                JournalAction.UPDATE,
                SupplierReceiptServiceImpl.RESOURCE_TYPE,
                saved.getId(),
                describe(saved, before, request));
        return receiptViews.of(saved);
    }

    private void move(SupplierReceipt receipt, SupplierReceiptCorrectionWDto request, BigDecimal difference) {
        if (difference.signum() == 0) {
            return;
        }
        var requested = request.locationId();
        var locationId = requested == null ? receipt.getLocationId() : requested;
        countedStockGuard.requireStillOpen(List.of(locationId), "corrigez cette quantité demain");
        stockMovementService.record(new StockMovementCommand(
                request.articleId(), locationId, StockMovementType.RECEIPT, difference, receipt.getId()));
    }

    /** E.g. "Correction de la réception REC-000003, ART-0001, quantité 100 → 10 : erreur de saisie". */
    private static String describe(
            SupplierReceipt receipt, SupplierReceiptLine before, SupplierReceiptCorrectionWDto request) {
        return "Correction de la réception %s, %s%s%s : %s"
                .formatted(
                        receipt.getNumber(),
                        before.getArticleCode(),
                        change("quantité", before.getQuantity(), request.quantity(), ""),
                        change("coût", before.getUnitCost(), request.unitCost(), " Ar"),
                        request.reason().strip());
    }

    /** Empty when the value stays the same. */
    private static String change(String label, BigDecimal before, BigDecimal after, String unit) {
        return before.compareTo(after) == 0 ? "" : ", %s %s → %s%s".formatted(label, plain(before), plain(after), unit);
    }

    private static String plain(BigDecimal value) {
        return FrenchNumbers.number(value);
    }
}
