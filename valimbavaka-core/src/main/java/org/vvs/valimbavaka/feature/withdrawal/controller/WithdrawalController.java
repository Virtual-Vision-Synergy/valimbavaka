package org.vvs.valimbavaka.feature.withdrawal.controller;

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

import org.vvs.valimbavaka.feature.withdrawal.domain.WithdrawalFilter;
import org.vvs.valimbavaka.feature.withdrawal.domain.WithdrawalStatus;
import org.vvs.valimbavaka.feature.withdrawal.dto.WithdrawalCancellationWDto;
import org.vvs.valimbavaka.feature.withdrawal.dto.WithdrawalConfirmationWDto;
import org.vvs.valimbavaka.feature.withdrawal.dto.WithdrawalCorrectionWDto;
import org.vvs.valimbavaka.feature.withdrawal.dto.WithdrawalRDto;
import org.vvs.valimbavaka.feature.withdrawal.dto.WithdrawalSummaryRDto;
import org.vvs.valimbavaka.feature.withdrawal.dto.WithdrawalWDto;
import org.vvs.valimbavaka.feature.withdrawal.service.WithdrawalPreparationService;
import org.vvs.valimbavaka.feature.withdrawal.service.WithdrawalService;
import org.vvs.valimbavaka.security.annotation.HasPermission;
import org.vvs.valimbavaka.security.idempotency.IdempotencyFilter;
import org.vvs.valimbavaka.shared.dto.PageQuery;
import org.vvs.valimbavaka.shared.dto.PageResponse;
import org.vvs.valimbavaka.shared.excel.annotation.ExcelExport;

/**
 * Withdrawals (DEP-02): only the administrator records, reads and cancels them (DEP-03), and confirms the prepared ones
 * (DEP-04).
 * Never deleted (JNL-02); only the amount received is corrected, with a reason (DEP-05).
 */
@Tag(name = "Withdrawals")
@ApiResponses({
    @ApiResponse(responseCode = "400", description = "Malformed request (MALFORMED_REQUEST)"),
    @ApiResponse(responseCode = "401", description = "Not authenticated (UNAUTHENTICATED)"),
    @ApiResponse(responseCode = "403", description = "Missing permission (FORBIDDEN)"),
    @ApiResponse(responseCode = "422", description = "Invalid data or period (VALIDATION_FAILED)")
})
@RestController
@RequestMapping("/api/v1/withdrawals")
@Validated
public class WithdrawalController {

    private final WithdrawalService withdrawalService;
    private final WithdrawalPreparationService preparationService;

    public WithdrawalController(WithdrawalService withdrawalService, WithdrawalPreparationService preparationService) {
        this.withdrawalService = withdrawalService;
        this.preparationService = preparationService;
    }

    @GetMapping
    @Operation(summary = "Withdrawals of a period, most recent first; /export downloads the xlsx, /export/pdf the PDF")
    @ApiResponse(responseCode = "200", description = "Page of withdrawals")
    @HasPermission("withdrawals.read")
    @ExcelExport(target = "withdrawals", filename = "decaissements", sheet = "Décaissements", title = "Décaissements")
    public PageResponse<WithdrawalRDto> getWithdrawals(
            @Valid PageQuery query,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) @Nullable WithdrawalStatus status) {
        return withdrawalService.getWithdrawals(query, new WithdrawalFilter(from, to, status));
    }

    @GetMapping("/summary")
    @Operation(summary = "Total of the withdrawals done in a period, and of the prepared ones to confirm")
    @ApiResponse(responseCode = "200", description = "Total, cancelled withdrawals left out")
    @HasPermission("withdrawals.read")
    public WithdrawalSummaryRDto getSummary(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return withdrawalService.getSummary(from, to);
    }

    @PostMapping
    @Operation(summary = "Records a withdrawal on today's business day")
    @ApiResponse(responseCode = "201", description = "Withdrawal recorded; it lowers the expected cash, not the net")
    @ApiResponse(responseCode = "409", description = "The day is not open (CONFLICT)")
    @HasPermission("withdrawals.create")
    public ResponseEntity<WithdrawalRDto> recordWithdrawal(
            @Valid @RequestBody WithdrawalWDto request,
            @RequestHeader(name = IdempotencyFilter.KEY_HEADER, required = false) @Nullable UUID requestKey) {
        var created = withdrawalService.recordWithdrawal(request, requestKey);
        return ResponseEntity.created(URI.create("/api/v1/withdrawals/" + created.id()))
                .body(created);
    }

    @PostMapping("/{id}/confirmation")
    @Operation(summary = "Confirms a prepared withdrawal with the amount received; a difference is a gap to review")
    @ApiResponse(responseCode = "200", description = "Withdrawal VALIDATED")
    @ApiResponse(responseCode = "404", description = "Unknown withdrawal (NOT_FOUND)")
    @ApiResponse(responseCode = "409", description = "Already done or cancelled (CONFLICT)")
    @HasPermission("withdrawals.confirm")
    public WithdrawalRDto confirmWithdrawal(
            @PathVariable UUID id, @Valid @RequestBody WithdrawalConfirmationWDto request) {
        return preparationService.confirm(id, request);
    }

    @PostMapping("/{id}/correction")
    @Operation(
            summary = "Corrects the amount received of a confirmed withdrawal, with a reason",
            description = "Also once its day is closed: no till changes, the gap to review follows the new amount.")
    @ApiResponse(responseCode = "200", description = "Amount corrected")
    @ApiResponse(responseCode = "404", description = "Unknown withdrawal (NOT_FOUND)")
    @ApiResponse(responseCode = "409", description = "Not prepared then confirmed, or cancelled (CONFLICT)")
    @HasPermission("withdrawals.confirm")
    public WithdrawalRDto correctWithdrawal(
            @PathVariable UUID id, @Valid @RequestBody WithdrawalCorrectionWDto request) {
        return preparationService.correct(id, request);
    }

    @PostMapping("/{id}/cancellation")
    @Operation(
            summary = "Cancels a withdrawal while its day is still open, with a reason",
            description = "One still prepared is cancelled later too: its cash goes back to the till of today.")
    @ApiResponse(responseCode = "200", description = "Withdrawal CANCELLED")
    @ApiResponse(responseCode = "404", description = "Unknown withdrawal (NOT_FOUND)")
    @ApiResponse(responseCode = "409", description = "Already cancelled or day closed (CONFLICT)")
    @HasPermission("withdrawals.cancel")
    public WithdrawalRDto cancelWithdrawal(
            @PathVariable UUID id, @Valid @RequestBody WithdrawalCancellationWDto request) {
        return withdrawalService.cancelWithdrawal(id, request.reason());
    }
}
