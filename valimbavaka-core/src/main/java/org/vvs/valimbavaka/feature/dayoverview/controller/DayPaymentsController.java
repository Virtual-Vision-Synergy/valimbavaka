package org.vvs.valimbavaka.feature.dayoverview.controller;

import java.time.LocalDate;
import java.util.UUID;

import org.jspecify.annotations.Nullable;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;

import org.vvs.valimbavaka.feature.dayoverview.dto.DayPaymentsRDto;
import org.vvs.valimbavaka.feature.dayoverview.service.DayPaymentsService;
import org.vvs.valimbavaka.feature.sale.domain.SaleFilter;
import org.vvs.valimbavaka.security.annotation.HasPermission;

/** Money of a day by payment method (VTE-13), shown above the list of its sales. */
@Tag(name = "Business days")
@ApiResponses({
    @ApiResponse(responseCode = "400", description = "Malformed request (MALFORMED_REQUEST)"),
    @ApiResponse(responseCode = "401", description = "Not authenticated (UNAUTHENTICATED)"),
    @ApiResponse(responseCode = "403", description = "Missing permission (FORBIDDEN)")
})
@RestController
@RequestMapping("/api/v1/days")
@Validated
public class DayPaymentsController {

    private final DayPaymentsService dayPaymentsService;

    public DayPaymentsController(DayPaymentsService dayPaymentsService) {
        this.dayPaymentsService = dayPaymentsService;
    }

    @GetMapping("/payments")
    @Operation(
            summary = "Money of one business day by payment method",
            description =
                    "Sales, refunds and salon services, by the rules of the closing. Today by default. The cash of"
                            + " a day still open is left out for a user who counts the till blind.")
    @ApiResponse(responseCode = "200", description = "Totals of the methods used that day")
    @HasPermission("sales.read")
    public DayPaymentsRDto getPayments(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) @Nullable LocalDate date,
            @RequestParam(required = false) @Nullable UUID salesChannelId,
            @RequestParam(required = false) @Nullable UUID sellerId) {
        return dayPaymentsService.getPayments(new SaleFilter(date, salesChannelId, sellerId));
    }
}
