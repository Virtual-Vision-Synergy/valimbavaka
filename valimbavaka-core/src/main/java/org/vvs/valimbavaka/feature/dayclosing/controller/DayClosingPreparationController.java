package org.vvs.valimbavaka.feature.dayclosing.controller;

import java.time.LocalDate;
import java.util.UUID;

import jakarta.validation.Valid;

import org.jspecify.annotations.Nullable;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;

import org.vvs.valimbavaka.feature.dayclosing.dto.ClosingCashRDto;
import org.vvs.valimbavaka.feature.dayclosing.dto.ClosingPreparationWDto;
import org.vvs.valimbavaka.feature.dayclosing.service.DayClosingPreparationService;
import org.vvs.valimbavaka.security.annotation.HasPermission;

/** Withdrawal prepared by the closing (DEP-04); the administrator confirms it at {@code /api/v1/withdrawals}. */
@Tag(name = "Business days")
@ApiResponses({
    @ApiResponse(responseCode = "400", description = "Malformed request (MALFORMED_REQUEST)"),
    @ApiResponse(responseCode = "401", description = "Not authenticated (UNAUTHENTICATED)"),
    @ApiResponse(responseCode = "403", description = "Missing permission (FORBIDDEN)"),
    @ApiResponse(responseCode = "404", description = "Till or preparation not found (NOT_FOUND)"),
    @ApiResponse(responseCode = "409", description = "Day not open, or preparation already made or done (CONFLICT)")
})
@RestController
@RequestMapping("/api/v1/days/closing/cash/preparations")
@Validated
public class DayClosingPreparationController {

    private final DayClosingPreparationService preparationService;

    public DayClosingPreparationController(DayClosingPreparationService preparationService) {
        this.preparationService = preparationService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(
            summary = "Saves the count of a till and prepares its withdrawal, today by default",
            description = "The prepared cash leaves the till: the next day starts with the rest.")
    @ApiResponse(responseCode = "201", description = "Cash of the day with the preparation")
    @ApiResponse(responseCode = "422", description = "Amount missing or above the counted cash (VALIDATION_FAILED)")
    @HasPermission("withdrawals.prepare")
    public ClosingCashRDto prepare(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) @Nullable LocalDate date,
            @Valid @RequestBody ClosingPreparationWDto request) {
        return preparationService.prepare(date, request);
    }

    @PostMapping("/{locationId}/cancellation")
    @Operation(summary = "Puts the prepared cash of a till back in it, before the lock")
    @ApiResponse(responseCode = "200", description = "Cash of the day without the preparation")
    @HasPermission("withdrawals.prepare")
    public ClosingCashRDto cancel(
            @PathVariable UUID locationId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) @Nullable LocalDate date) {
        return preparationService.cancel(date, locationId);
    }
}
