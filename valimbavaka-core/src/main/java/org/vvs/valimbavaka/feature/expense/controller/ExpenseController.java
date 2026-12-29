package org.vvs.valimbavaka.feature.expense.controller;

import java.net.URI;
import java.time.LocalDate;
import java.util.UUID;

import jakarta.validation.Valid;

import org.jspecify.annotations.Nullable;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;

import org.vvs.valimbavaka.feature.expense.domain.ExpenseCategory;
import org.vvs.valimbavaka.feature.expense.domain.ExpenseFilter;
import org.vvs.valimbavaka.feature.expense.domain.ExpenseStatus;
import org.vvs.valimbavaka.feature.expense.dto.ExpenseCancellationWDto;
import org.vvs.valimbavaka.feature.expense.dto.ExpenseRDto;
import org.vvs.valimbavaka.feature.expense.dto.ExpenseSummaryRDto;
import org.vvs.valimbavaka.feature.expense.dto.ExpenseWDto;
import org.vvs.valimbavaka.feature.expense.service.ExpenseService;
import org.vvs.valimbavaka.security.annotation.HasPermission;
import org.vvs.valimbavaka.security.idempotency.IdempotencyFilter;
import org.vvs.valimbavaka.shared.dto.PageQuery;
import org.vvs.valimbavaka.shared.dto.PageResponse;
import org.vvs.valimbavaka.shared.excel.annotation.ExcelExport;

/**
 * Internal expenses (DEP-01): administrator and seller record and read them, only the administrator cancels one.
 * Never updated nor deleted (JNL-02).
 */
@Tag(name = "Expenses")
@ApiResponses({
    @ApiResponse(responseCode = "400", description = "Malformed request (MALFORMED_REQUEST)"),
    @ApiResponse(responseCode = "401", description = "Not authenticated (UNAUTHENTICATED)"),
    @ApiResponse(responseCode = "403", description = "Missing permission (FORBIDDEN)"),
    @ApiResponse(responseCode = "422", description = "Invalid data or period (VALIDATION_FAILED)")
})
@RestController
@RequestMapping("/api/v1/expenses")
@Validated
public class ExpenseController {

    private final ExpenseService expenseService;

    public ExpenseController(ExpenseService expenseService) {
        this.expenseService = expenseService;
    }

    @GetMapping
    @Operation(summary = "Expenses of a period, most recent first; /export downloads the xlsx, /export/pdf the PDF")
    @ApiResponse(responseCode = "200", description = "Page of expenses")
    @HasPermission("expenses.read")
    @ExcelExport(target = "expenses", filename = "depenses", sheet = "Dépenses", title = "Dépenses internes")
    public PageResponse<ExpenseRDto> getExpenses(
            @Valid PageQuery query,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) @Nullable ExpenseCategory category,
            @RequestParam(required = false) @Nullable ExpenseStatus status) {
        return expenseService.getExpenses(query, new ExpenseFilter(from, to, category, status));
    }

    @GetMapping("/summary")
    @Operation(summary = "Totals of the validated expenses of a period: all, paid in cash, and by category")
    @ApiResponse(responseCode = "200", description = "Totals, cancelled expenses left out")
    @HasPermission("expenses.read")
    public ExpenseSummaryRDto getSummary(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return expenseService.getSummary(from, to);
    }

    @PostMapping
    @Operation(summary = "Records an expense on today's business day")
    @ApiResponse(responseCode = "201", description = "Expense recorded; paid in cash, it lowers the expected cash")
    @ApiResponse(responseCode = "409", description = "The day is not open (CONFLICT)")
    @HasPermission("expenses.create")
    public ResponseEntity<ExpenseRDto> recordExpense(
            @Valid @RequestBody ExpenseWDto request,
            @RequestHeader(name = IdempotencyFilter.KEY_HEADER, required = false) @Nullable UUID requestKey) {
        var created = expenseService.recordExpense(request, requestKey);
        return ResponseEntity.created(URI.create("/api/v1/expenses/" + created.id()))
                .body(created);
    }

    @PostMapping("/{id}/cancellation")
    @Operation(summary = "Cancels an expense while its day is still open, with a reason")
    @ApiResponse(responseCode = "200", description = "Expense CANCELLED")
    @ApiResponse(responseCode = "404", description = "Unknown expense (NOT_FOUND)")
    @ApiResponse(responseCode = "409", description = "Already cancelled or day closed (CONFLICT)")
    @HasPermission("expenses.cancel")
    public ExpenseRDto cancelExpense(@PathVariable UUID id, @Valid @RequestBody ExpenseCancellationWDto request) {
        return expenseService.cancelExpense(id, request.reason());
    }
}
