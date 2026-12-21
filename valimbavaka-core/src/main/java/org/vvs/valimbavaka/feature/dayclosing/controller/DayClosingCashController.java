package org.vvs.valimbavaka.feature.dayclosing.controller;

import jakarta.validation.Valid;

import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;

import org.vvs.valimbavaka.feature.dayclosing.dto.ClosingCashRDto;
import org.vvs.valimbavaka.feature.dayclosing.dto.ClosingCashWDto;
import org.vvs.valimbavaka.feature.dayclosing.dto.ClosingChecklistRDto;
import org.vvs.valimbavaka.feature.dayclosing.service.DayClosingCashService;
import org.vvs.valimbavaka.feature.dayclosing.service.DayClosingChecklistService;
import org.vvs.valimbavaka.security.annotation.HasPermission;

/** Closing of today, beside the stock (JR-06): evening cash by location and points to check before the lock. */
@Tag(name = "Business days")
@ApiResponses({
    @ApiResponse(responseCode = "400", description = "Malformed request (MALFORMED_REQUEST)"),
    @ApiResponse(responseCode = "401", description = "Not authenticated (UNAUTHENTICATED)"),
    @ApiResponse(responseCode = "403", description = "Missing permission (FORBIDDEN)")
})
@RestController
@RequestMapping("/api/v1/days")
@Validated
public class DayClosingCashController {

    private final DayClosingCashService dayClosingCashService;
    private final DayClosingChecklistService dayClosingChecklistService;

    public DayClosingCashController(
            DayClosingCashService dayClosingCashService, DayClosingChecklistService dayClosingChecklistService) {
        this.dayClosingCashService = dayClosingCashService;
        this.dayClosingChecklistService = dayClosingChecklistService;
    }

    @GetMapping("/closing/cash")
    @Operation(
            summary = "Evening cash of today",
            description = "Per location: cash expected from the sales, other payment methods, counted cash and gap."
                    + " The salon services are given apart, their payment method is not recorded.")
    @ApiResponse(responseCode = "200", description = "Cash of today")
    @ApiResponse(responseCode = "409", description = "Today's day is not opened (CONFLICT)")
    @HasPermission("days.close")
    public ClosingCashRDto getCash() {
        return dayClosingCashService.getCash();
    }

    @PutMapping("/closing/cash")
    @Operation(
            summary = "Saves the counted cash of today",
            description = "One amount per location, all or nothing; a new count replaces the previous one and the"
                    + " locations left out keep theirs.")
    @ApiResponse(responseCode = "200", description = "Cash of today with the saved counts")
    @ApiResponse(responseCode = "404", description = "Location not part of the closing (NOT_FOUND)")
    @ApiResponse(responseCode = "409", description = "Today's day is not open (CONFLICT)")
    @ApiResponse(responseCode = "422", description = "Invalid amount or location sent twice (VALIDATION_FAILED)")
    @HasPermission("days.close")
    public ClosingCashRDto saveCash(@Valid @RequestBody ClosingCashWDto request) {
        return dayClosingCashService.saveCash(request);
    }

    @GetMapping("/closing/checklist")
    @Operation(
            summary = "Points to check before the lock",
            description = "Deliveries of today settled out of the scheduled ones, and late shooting exits. Warnings"
                    + " only: they never block the lock.")
    @ApiResponse(responseCode = "200", description = "Points to check")
    @HasPermission("days.close")
    public ClosingChecklistRDto getChecklist() {
        return dayClosingChecklistService.getChecklist();
    }
}
