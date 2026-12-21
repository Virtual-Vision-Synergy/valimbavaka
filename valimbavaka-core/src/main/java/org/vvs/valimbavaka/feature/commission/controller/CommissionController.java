package org.vvs.valimbavaka.feature.commission.controller;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.UUID;

import jakarta.validation.Valid;

import org.jspecify.annotations.Nullable;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;

import org.vvs.valimbavaka.feature.commission.dto.CommissionFollowUpRDto;
import org.vvs.valimbavaka.feature.commission.dto.CommissionRDto;
import org.vvs.valimbavaka.feature.commission.dto.CommissionRecalculationRDto;
import org.vvs.valimbavaka.feature.commission.dto.CommissionRecalculationWDto;
import org.vvs.valimbavaka.feature.commission.dto.CommissionValidationRDto;
import org.vvs.valimbavaka.feature.commission.dto.CommissionValidationWDto;
import org.vvs.valimbavaka.feature.commission.dto.SellerCommissionRDto;
import org.vvs.valimbavaka.feature.commission.service.CommissionFollowUpService;
import org.vvs.valimbavaka.feature.commission.service.CommissionRecalculationService;
import org.vvs.valimbavaka.feature.commission.service.CommissionService;
import org.vvs.valimbavaka.feature.commission.service.CommissionValidationService;
import org.vvs.valimbavaka.security.annotation.HasPermission;
import org.vvs.valimbavaka.shared.dto.PageQuery;
import org.vvs.valimbavaka.shared.dto.PageResponse;
import org.vvs.valimbavaka.shared.excel.annotation.ExcelExport;

/**
 * Commissions computed automatically on sales and salon services (COM-02). Read only: they are computed by the server
 * when the operation is recorded; the administrator consults those of every seller ({@code commissions.read-all}) and
 * validates them seller by seller before payout ({@code commissions.validate}, COM-03) and recalculates the ones not
 * yet validated ({@code commissions.recalculate}, COM-05).
 */
@Tag(name = "Commissions")
@ApiResponses({
    @ApiResponse(responseCode = "400", description = "Malformed request (MALFORMED_REQUEST)"),
    @ApiResponse(responseCode = "401", description = "Not authenticated (UNAUTHENTICATED)"),
    @ApiResponse(responseCode = "403", description = "Missing permission (FORBIDDEN)")
})
@RestController
@RequestMapping("/api/v1/commissions")
@Validated
public class CommissionController {

    private final CommissionService commissionService;
    private final CommissionValidationService validationService;
    private final CommissionFollowUpService followUpService;
    private final CommissionRecalculationService recalculationService;

    public CommissionController(
            CommissionService commissionService,
            CommissionValidationService validationService,
            CommissionFollowUpService followUpService,
            CommissionRecalculationService recalculationService) {
        this.commissionService = commissionService;
        this.validationService = validationService;
        this.followUpService = followUpService;
        this.recalculationService = recalculationService;
    }

    @GetMapping
    @Operation(summary = "Paged list of computed commissions, filterable by seller and business days (inclusive)")
    @ApiResponse(responseCode = "200", description = "Page of commissions")
    @ApiResponse(responseCode = "422", description = "Invalid page or period (VALIDATION_FAILED)")
    @HasPermission("commissions.read-all")
    public PageResponse<CommissionRDto> getCommissions(
            @Valid PageQuery query,
            @RequestParam(required = false) @Nullable UUID sellerId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) @Nullable LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) @Nullable LocalDate to) {
        return commissionService.getCommissions(query, sellerId, from, to);
    }

    @GetMapping("/exportable")
    @Operation(
            summary = "Rows of the payroll export: the list without the cancelled commissions",
            description = "/exportable/export (xlsx) and /exportable/export/pdf download them (COM-05).")
    @ApiResponse(responseCode = "200", description = "Page of commissions")
    @ApiResponse(responseCode = "422", description = "Invalid page or period (VALIDATION_FAILED)")
    @HasPermission("commissions.read-all")
    @ExcelExport(target = "commissions", filename = "commissions", sheet = "Commissions", title = "Commissions")
    public PageResponse<CommissionRDto> getPayableCommissions(
            @Valid PageQuery query,
            @RequestParam(required = false) @Nullable UUID sellerId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) @Nullable LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) @Nullable LocalDate to) {
        return commissionService.getPayableCommissions(query, sellerId, from, to);
    }

    @GetMapping("/sellers")
    @Operation(summary = "Sellers with their commissions to validate and validated over business days (inclusive)")
    @ApiResponse(responseCode = "200", description = "Page of sellers, by name")
    @ApiResponse(responseCode = "422", description = "Invalid page or period (VALIDATION_FAILED)")
    @HasPermission("commissions.read-all")
    public PageResponse<SellerCommissionRDto> getSellers(
            @Valid PageQuery query,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return validationService.getSellerSummaries(query, from, to);
    }

    @GetMapping("/follow-up")
    @Operation(
            summary = "Commission and monthly target of a seller for a month; a seller only sees her own",
            description = "Month yyyy-MM in Madagascar time (current month by default). A seller's sellerId is "
                    + "ignored; the administrator must name the seller. Cancelled commissions are not counted.")
    @ApiResponse(responseCode = "200", description = "Totals of the month and progress towards the target")
    @ApiResponse(responseCode = "404", description = "Not a seller (NOT_FOUND)")
    @ApiResponse(responseCode = "422", description = "Administrator without sellerId (VALIDATION_FAILED)")
    @HasPermission("commissions.read")
    public CommissionFollowUpRDto getFollowUp(
            @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM") @Nullable YearMonth month,
            @RequestParam(required = false) @Nullable UUID sellerId) {
        return followUpService.getFollowUp(sellerId, month);
    }

    @GetMapping("/follow-up/lines")
    @Operation(
            summary = "Commission of each sale of a seller for a month (base, rate, amount, status), paged",
            description = "Same scope as the follow-up: a seller only sees her own lines.")
    @ApiResponse(responseCode = "200", description = "Page of commissions, most recent business day first")
    @ApiResponse(responseCode = "404", description = "Not a seller (NOT_FOUND)")
    @ApiResponse(responseCode = "422", description = "Invalid page or administrator without sellerId")
    @HasPermission("commissions.read")
    public PageResponse<CommissionRDto> getFollowUpLines(
            @Valid PageQuery query,
            @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM") @Nullable YearMonth month,
            @RequestParam(required = false) @Nullable UUID sellerId) {
        return followUpService.getLines(query, sellerId, month);
    }

    @GetMapping("/follow-up/statement")
    @Operation(
            summary = "Statement of a seller for a month: the lines without the cancelled commissions",
            description = "/statement/export (xlsx) and /statement/export/pdf download it (COM-05); the server imposes "
                    + "the identifier of a seller.")
    @ApiResponse(responseCode = "200", description = "Page of commissions, most recent business day first")
    @ApiResponse(responseCode = "404", description = "Not a seller (NOT_FOUND)")
    @ApiResponse(responseCode = "422", description = "Invalid page or administrator without sellerId")
    @HasPermission("commissions.read")
    @ExcelExport(target = "commissions", filename = "releve-commissions", sheet = "Relevé", title = "Relevé")
    public PageResponse<CommissionRDto> getStatement(
            @Valid PageQuery query,
            @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM") @Nullable YearMonth month,
            @RequestParam(required = false) @Nullable UUID sellerId) {
        return followUpService.getStatement(query, sellerId, month);
    }

    @PostMapping("/validation")
    @Operation(summary = "Validates the computed commissions of a seller over business days (inclusive)")
    @ApiResponse(responseCode = "200", description = "Commissions validated")
    @ApiResponse(responseCode = "404", description = "No commission for this seller over the period (NOT_FOUND)")
    @ApiResponse(responseCode = "409", description = "Already validated (CONFLICT)")
    @ApiResponse(responseCode = "422", description = "Invalid data or period (VALIDATION_FAILED)")
    @HasPermission("commissions.validate")
    public CommissionValidationRDto validate(@Valid @RequestBody CommissionValidationWDto request) {
        return validationService.validate(request);
    }

    @PostMapping("/recalculation")
    @Operation(
            summary = "Recalculates the computed commissions over business days (inclusive), of a seller or of all",
            description = "Validated commissions are final and cancelled ones no longer count: neither is touched. "
                    + "Running it twice changes nothing the second time.")
    @ApiResponse(responseCode = "200", description = "Counts of commissions updated, unchanged and left validated")
    @ApiResponse(responseCode = "422", description = "Invalid data, inverted or longer than a year (VALIDATION_FAILED)")
    @HasPermission("commissions.recalculate")
    public CommissionRecalculationRDto recalculate(@Valid @RequestBody CommissionRecalculationWDto request) {
        return recalculationService.recalculate(request);
    }
}
