package org.vvs.valimbavaka.feature.stock.service.impl;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.PageImpl;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import org.vvs.valimbavaka.core.exception.NotFoundException;
import org.vvs.valimbavaka.feature.journal.domain.JournalAction;
import org.vvs.valimbavaka.feature.journal.service.JournalService;
import org.vvs.valimbavaka.feature.stock.domain.StockMovementCommand;
import org.vvs.valimbavaka.feature.stock.domain.StockMovementType;
import org.vvs.valimbavaka.feature.stock.domain.SupplierReceipt;
import org.vvs.valimbavaka.feature.stock.domain.SupplierReceiptLine;
import org.vvs.valimbavaka.feature.stock.dto.ReceiptShortageRDto;
import org.vvs.valimbavaka.feature.stock.dto.SupplierReceiptRDto;
import org.vvs.valimbavaka.feature.stock.dto.SupplierReceiptWDto;
import org.vvs.valimbavaka.feature.stock.repository.ArticleUnitCost;
import org.vvs.valimbavaka.feature.stock.repository.SupplierReceiptRepository;
import org.vvs.valimbavaka.feature.stock.service.CountedStockGuard;
import org.vvs.valimbavaka.feature.stock.service.RestockOrderService;
import org.vvs.valimbavaka.feature.stock.service.StockMovementService;
import org.vvs.valimbavaka.feature.stock.service.SupplierReceiptService;
import org.vvs.valimbavaka.shared.dto.PageQuery;
import org.vvs.valimbavaka.shared.dto.PageResponse;
import org.vvs.valimbavaka.shared.dto.SortDirection;
import org.vvs.valimbavaka.shared.text.FrenchNumbers;

@Service
@Transactional(readOnly = true)
public class SupplierReceiptServiceImpl implements SupplierReceiptService {

    static final String RESOURCE_TYPE = "SUPPLIER_RECEIPT";
    private static final String NOT_FOUND = "Réception fournisseur introuvable : ";
    private static final Set<String> SORT_FIELDS = Set.of("createdAt", "number");

    private final SupplierReceiptRepository supplierReceiptRepository;
    private final SupplierReceiptPolicy policy;
    private final RestockOrderService restockOrderService;
    private final StockMovementService stockMovementService;
    private final CountedStockGuard countedStockGuard;
    private final ReceiptViews receiptViews;
    private final JournalService journalService;

    SupplierReceiptServiceImpl(
            SupplierReceiptRepository supplierReceiptRepository,
            SupplierReceiptPolicy policy,
            RestockOrderService restockOrderService,
            StockMovementService stockMovementService,
            CountedStockGuard countedStockGuard,
            ReceiptViews receiptViews,
            JournalService journalService) {
        this.supplierReceiptRepository = supplierReceiptRepository;
        this.policy = policy;
        this.restockOrderService = restockOrderService;
        this.stockMovementService = stockMovementService;
        this.countedStockGuard = countedStockGuard;
        this.receiptViews = receiptViews;
        this.journalService = journalService;
    }

    @Override
    @Transactional
    public SupplierReceiptRDto receive(SupplierReceiptWDto request, @Nullable UUID requestKey) {
        var recorded = requestKey == null
                ? null
                : supplierReceiptRepository.findByRequestKey(requestKey).orElse(null);
        if (recorded != null) {
            return receiptViews.of(recorded);
        }
        var command = policy.check(request);
        countedStockGuard.requireStillOpen(
                List.of(command.locationId()), "réceptionnez à l'entrepôt, ou enregistrez cette réception demain");
        var number = "REC-%06d".formatted(supplierReceiptRepository.nextNumber());
        var orderId = command.restockOrderId();
        var origin = orderId == null ? "saisie libre" : "bon " + restockOrderService.markReceived(orderId, number);
        var receipt = supplierReceiptRepository.save(
                SupplierReceipt.create(number, command).enteredBy(requestKey));
        stockMovementService.recordAll(movements(receipt));
        var view = receiptViews.of(receipt);
        var description = "Réception %s du fournisseur %s (%s) : %d article(s), %s unité(s)%s"
                .formatted(
                        number,
                        receipt.getSupplierName(),
                        origin,
                        receipt.getLines().size(),
                        units(receipt),
                        missing(view.shortages()));
        journalService.record(JournalAction.CREATE, RESOURCE_TYPE, receipt.getId(), description);
        return view;
    }

    @Override
    public PageResponse<SupplierReceiptRDto> getReceipts(PageQuery query) {
        var page = supplierReceiptRepository.findAll(query.toPageable(SORT_FIELDS, "createdAt", SortDirection.DESC));
        return PageResponse.from(
                new PageImpl<>(receiptViews.of(page.getContent()), page.getPageable(), page.getTotalElements()));
    }

    @Override
    public Map<UUID, BigDecimal> getLastUnitCosts(Collection<UUID> articleIds) {
        if (articleIds.isEmpty()) {
            return Map.of();
        }
        return supplierReceiptRepository.findLastUnitCosts(articleIds).stream()
                .collect(Collectors.toMap(ArticleUnitCost::articleId, ArticleUnitCost::unitCost));
    }

    @Override
    public SupplierReceiptRDto getReceiptById(UUID receiptId) {
        return receiptViews.of(findReceipt(receiptId));
    }

    @Override
    @Transactional
    public SupplierReceiptRDto reverse(UUID receiptId, String reason) {
        var receipt = findReceipt(receiptId);
        var inverse = inverseMovements(receiptId);
        var locationIds = inverse.stream()
                .map(StockMovementCommand::locationId)
                .distinct()
                .toList();
        countedStockGuard.requireStillOpen(locationIds, "annulez cette réception demain");
        receipt.reverse();
        stockMovementService.recordAll(inverse);
        var saved = supplierReceiptRepository.save(receipt);
        var orderId = saved.getRestockOrderId();
        if (orderId != null) {
            restockOrderService.reopen(orderId, saved.getNumber());
        }
        journalService.record(
                JournalAction.REVERSE,
                RESOURCE_TYPE,
                saved.getId(),
                "Contre-passation de la réception %s : %s".formatted(saved.getNumber(), reason.strip()));
        return receiptViews.of(saved);
    }

    private SupplierReceipt findReceipt(UUID receiptId) {
        return supplierReceiptRepository
                .findById(receiptId)
                .orElseThrow(() -> new NotFoundException(NOT_FOUND + receiptId));
    }

    /** One {@code RECEIPT} movement per line in the receipt location. */
    private static List<StockMovementCommand> movements(SupplierReceipt receipt) {
        return receipt.getLines().stream()
                .filter(line -> line.getQuantity().signum() != 0)
                .map(line -> new StockMovementCommand(
                        line.getArticleId(),
                        receipt.getLocationId(),
                        StockMovementType.RECEIPT,
                        line.getQuantity(),
                        receipt.getId()))
                .toList();
    }

    /** Takes back what the receipt and its corrections (STK-07) really left, each quantity where it entered. */
    private List<StockMovementCommand> inverseMovements(UUID receiptId) {
        return stockMovementService.getBalancesOf(receiptId).stream()
                .map(balance -> new StockMovementCommand(
                        balance.articleId(),
                        balance.locationId(),
                        StockMovementType.RECEIPT,
                        balance.quantity().negate(),
                        receiptId))
                .toList();
    }

    /** E.g. {@code , manque ART-0001 (45 sur 50)}; empty when everything ordered came. */
    private static String missing(List<ReceiptShortageRDto> shortages) {
        if (shortages.isEmpty()) {
            return "";
        }
        return shortages.stream()
                .map(line -> "%s (%s sur %s)"
                        .formatted(line.articleCode(), plain(line.receivedQuantity()), plain(line.orderedQuantity())))
                .collect(Collectors.joining(", ", ", manque ", ""));
    }

    private static String units(SupplierReceipt receipt) {
        return plain(receipt.getLines().stream()
                .map(SupplierReceiptLine::getQuantity)
                .reduce(BigDecimal.ZERO, BigDecimal::add));
    }

    private static String plain(BigDecimal quantity) {
        return FrenchNumbers.number(quantity);
    }
}
