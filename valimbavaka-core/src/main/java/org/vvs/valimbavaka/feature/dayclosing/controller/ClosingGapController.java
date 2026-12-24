package org.vvs.valimbavaka.feature.dayclosing.controller;

import java.time.LocalDate;
import java.util.UUID;

import jakarta.validation.Valid;

import org.jspecify.annotations.Nullable;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;

import org.vvs.valimbavaka.feature.dayclosing.domain.ClosingGapStatus;
import org.vvs.valimbavaka.feature.dayclosing.dto.ClosingGapEntryRDto;
import org.vvs.valimbavaka.feature.dayclosing.dto.ClosingGapFilter;
import org.vvs.valimbavaka.feature.dayclosing.dto.ClosingGapReviewWDto;
import org.vvs.valimbavaka.feature.dayclosing.service.ClosingGapReviewService;
import org.vvs.valimbavaka.security.annotation.HasPermission;
import org.vvs.valimbavaka.shared.dto.PageQuery;
import org.vvs.valimbavaka.shared.dto.PageResponse;

/** Gaps found by the closings (JR-09), administrator only. */
@Tag(name = "Business days")
@ApiResponses({
    @ApiResponse(responseCode = "400", description = "Malformed request (MALFORMED_REQUEST)"),
    @ApiResponse(responseCode = "401", description = "Not authenticated (UNAUTHENTICATED)"),
    @ApiResponse(responseCode = "403", description = "Missing permission (FORBIDDEN)"),
    @ApiResponse(responseCode = "422", description = "Invalid data (VALIDATION_FAILED)")
})
@RestController
@RequestMapping("/api/v1/days/closing/gaps")
@Validated
public class ClosingGapController {

    private final ClosingGapReviewService gapReviewService;

    public ClosingGapController(ClosingGapReviewService gapReviewService) {
        this.gapReviewService = gapReviewService;
    }

    @GetMapping
    @Operation(summary = "Gaps of stock and cash found by the closings, most recent day first")
    @ApiResponse(responseCode = "200", description = "Page of gaps")
    @HasPermission("days.review-gaps")
    public PageResponse<ClosingGapEntryRDto> getGaps(
            @Valid PageQuery query,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) @Nullable LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) @Nullable LocalDate to,
            @RequestParam(required = false) @Nullable ClosingGapStatus status) {
        return gapReviewService.getGaps(query, new ClosingGapFilter(from, to, status));
    }

    @PutMapping("/{gapId}/review")
    @Operation(
            summary = "Decides what a gap was",
            description = "A new decision replaces the previous one. Neither the stock nor the cash changes.")
    @ApiResponse(responseCode = "200", description = "Gap with its decision")
    @ApiResponse(responseCode = "404", description = "Unknown gap (NOT_FOUND)")
    @HasPermission("days.review-gaps")
    public ClosingGapEntryRDto review(@PathVariable UUID gapId, @Valid @RequestBody ClosingGapReviewWDto request) {
        return gapReviewService.review(gapId, request);
    }
}
