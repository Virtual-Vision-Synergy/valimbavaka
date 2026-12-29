package org.vvs.valimbavaka.feature.stock.controller;

import java.net.URI;
import java.util.UUID;

import jakarta.validation.Valid;

import org.jspecify.annotations.Nullable;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;

import org.vvs.valimbavaka.feature.stock.dto.SupplierReceiptCorrectionWDto;
import org.vvs.valimbavaka.feature.stock.dto.SupplierReceiptRDto;
import org.vvs.valimbavaka.feature.stock.dto.SupplierReceiptReversalWDto;
import org.vvs.valimbavaka.feature.stock.dto.SupplierReceiptWDto;
import org.vvs.valimbavaka.feature.stock.service.SupplierReceiptCorrectionService;
import org.vvs.valimbavaka.feature.stock.service.SupplierReceiptService;
import org.vvs.valimbavaka.security.annotation.HasPermission;
import org.vvs.valimbavaka.security.idempotency.IdempotencyFilter;
import org.vvs.valimbavaka.shared.dto.PageQuery;
import org.vvs.valimbavaka.shared.dto.PageResponse;

/**
 * Supplier receipts (STK-06), recorded with {@code stocks.receive}. Never deleted: the administrator reverses a receipt
 * or corrects one of its lines (STK-07).
 */
@Tag(name = "Supplier receipts")
@ApiResponses({
    @ApiResponse(responseCode = "400", description = "Malformed request (MALFORMED_REQUEST)"),
    @ApiResponse(responseCode = "401", description = "Not authenticated (UNAUTHENTICATED)"),
    @ApiResponse(responseCode = "403", description = "Missing permission (FORBIDDEN)")
})
@RestController
@RequestMapping("/api/v1/stocks/receipts")
@Validated
public class SupplierReceiptController {

    private final SupplierReceiptService supplierReceiptService;
    private final SupplierReceiptCorrectionService supplierReceiptCorrectionService;

    public SupplierReceiptController(
            SupplierReceiptService supplierReceiptService,
            SupplierReceiptCorrectionService supplierReceiptCorrectionService) {
        this.supplierReceiptService = supplierReceiptService;
        this.supplierReceiptCorrectionService = supplierReceiptCorrectionService;
    }

    @PostMapping
    @Operation(summary = "Records a supplier delivery: the received goods enter the stock")
    @ApiResponse(responseCode = "201", description = "Receipt recorded")
    @ApiResponse(responseCode = "404", description = "Unknown supplier, article or restock order (NOT_FOUND)")
    @ApiResponse(responseCode = "409", description = "Restock order already received (CONFLICT)")
    @ApiResponse(responseCode = "422", description = "Invalid data (VALIDATION_FAILED)")
    @HasPermission("stocks.receive")
    public ResponseEntity<SupplierReceiptRDto> receive(
            @Valid @RequestBody SupplierReceiptWDto request,
            @RequestHeader(name = IdempotencyFilter.KEY_HEADER, required = false) @Nullable UUID requestKey) {
        var created = supplierReceiptService.receive(request, requestKey);
        return ResponseEntity.created(URI.create("/api/v1/stocks/receipts/" + created.id()))
                .body(created);
    }

    @GetMapping
    @Operation(summary = "Paged list of the supplier receipts with their lines, newest first")
    @ApiResponse(responseCode = "200", description = "Page of receipts")
    @ApiResponse(responseCode = "422", description = "Invalid paging (VALIDATION_FAILED)")
    @HasPermission("stocks.cost")
    public PageResponse<SupplierReceiptRDto> getReceipts(@Valid PageQuery query) {
        return supplierReceiptService.getReceipts(query);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Supplier receipt with its lines")
    @ApiResponse(responseCode = "200", description = "Receipt")
    @ApiResponse(responseCode = "404", description = "Receipt not found (NOT_FOUND)")
    @HasPermission("stocks.cost")
    public SupplierReceiptRDto getReceiptById(@PathVariable UUID id) {
        return supplierReceiptService.getReceiptById(id);
    }

    @PostMapping("/{id}/reverse")
    @Operation(summary = "Reverses a receipt: inverse stock movements, the receipt becomes REVERSED")
    @ApiResponse(responseCode = "200", description = "Receipt reversed")
    @ApiResponse(responseCode = "404", description = "Receipt not found (NOT_FOUND)")
    @ApiResponse(responseCode = "409", description = "Already reversed or goods no longer in stock (CONFLICT)")
    @ApiResponse(responseCode = "422", description = "Missing reason (VALIDATION_FAILED)")
    @HasPermission("stocks.reverse")
    public SupplierReceiptRDto reverse(@PathVariable UUID id, @Valid @RequestBody SupplierReceiptReversalWDto request) {
        return supplierReceiptService.reverse(id, request.reason());
    }

    @PostMapping("/{id}/corrections")
    @Operation(summary = "Corrects the quantity or the cost of one line: only the difference moves in the stock")
    @ApiResponse(responseCode = "200", description = "Receipt corrected")
    @ApiResponse(responseCode = "404", description = "Receipt not found or article not in it (NOT_FOUND)")
    @ApiResponse(responseCode = "409", description = "Receipt reversed or goods no longer in the location (CONFLICT)")
    @ApiResponse(responseCode = "422", description = "Nothing changed, or missing reason (VALIDATION_FAILED)")
    @HasPermission("stocks.reverse")
    public SupplierReceiptRDto correct(
            @PathVariable UUID id, @Valid @RequestBody SupplierReceiptCorrectionWDto request) {
        return supplierReceiptCorrectionService.correct(id, request);
    }
}
