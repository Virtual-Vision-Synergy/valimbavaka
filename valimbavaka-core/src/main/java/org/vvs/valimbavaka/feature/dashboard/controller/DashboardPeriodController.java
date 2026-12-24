package org.vvs.valimbavaka.feature.dashboard.controller;

import java.time.LocalDate;

import org.jspecify.annotations.Nullable;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;

import org.vvs.valimbavaka.feature.dashboard.dto.DashboardPeriodRDto;
import org.vvs.valimbavaka.feature.dashboard.service.DashboardPeriodService;
import org.vvs.valimbavaka.security.annotation.HasPermission;

/** Dashboard of the days chosen by the administrator (DSH-05). */
@Tag(name = "Dashboard")
@ApiResponses({
    @ApiResponse(responseCode = "401", description = "Not authenticated (UNAUTHENTICATED)"),
    @ApiResponse(responseCode = "403", description = "Missing permission (FORBIDDEN)")
})
@RestController
@RequestMapping("/api/v1/dashboard")
@Validated
public class DashboardPeriodController {

    private final DashboardPeriodService dashboardPeriodService;

    public DashboardPeriodController(DashboardPeriodService dashboardPeriodService) {
        this.dashboardPeriodService = dashboardPeriodService;
    }

    @GetMapping("/period")
    @Operation(
            summary = "Dashboard of a period",
            description = "Business days from..to inclusive (Madagascar time), at most 366; the last 7 days without any"
                    + " date. Turnover, expenses, net, sales and average basket compared with as many days just before,"
                    + " turnover per day, split by range and channel, best articles and sellers.")
    @ApiResponse(responseCode = "200", description = "Figures of the period")
    @ApiResponse(responseCode = "400", description = "Unreadable date (MALFORMED_REQUEST)")
    @ApiResponse(
            responseCode = "422",
            description = "One date missing, from after to or more than 366 days (VALIDATION_FAILED)")
    @HasPermission("reports.read")
    public DashboardPeriodRDto getPeriod(
            @Parameter(description = "First business day, yyyy-MM-dd")
                    @RequestParam(required = false)
                    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
                    @Nullable
                    LocalDate from,
            @Parameter(description = "Last business day, yyyy-MM-dd")
                    @RequestParam(required = false)
                    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
                    @Nullable
                    LocalDate to) {
        return dashboardPeriodService.getPeriod(from, to);
    }
}
