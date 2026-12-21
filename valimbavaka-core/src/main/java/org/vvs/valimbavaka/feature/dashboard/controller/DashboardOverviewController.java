package org.vvs.valimbavaka.feature.dashboard.controller;

import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;

import org.vvs.valimbavaka.feature.dashboard.dto.DashboardOverviewRDto;
import org.vvs.valimbavaka.feature.dashboard.service.DashboardOverviewService;
import org.vvs.valimbavaka.security.annotation.HasPermission;

/** State of the day, target, best articles and sellers of the month (DSH-01), read by the administrator's cockpit. */
@Tag(name = "Dashboard")
@ApiResponses({
    @ApiResponse(responseCode = "401", description = "Not authenticated (UNAUTHENTICATED)"),
    @ApiResponse(responseCode = "403", description = "Missing permission (FORBIDDEN)")
})
@RestController
@RequestMapping("/api/v1/dashboard")
@Validated
public class DashboardOverviewController {

    private final DashboardOverviewService dashboardOverviewService;

    public DashboardOverviewController(DashboardOverviewService dashboardOverviewService) {
        this.dashboardOverviewService = dashboardOverviewService;
    }

    @GetMapping("/overview")
    @Operation(
            summary = "State of the day and results of the month",
            description = "Opening and closing of today, turnover of the month against the target of the sellers, "
                    + "five best-selling articles and performance of each seller (Madagascar time).")
    @ApiResponse(responseCode = "200", description = "Frame of the cockpit")
    @HasPermission("reports.read")
    public DashboardOverviewRDto getOverview() {
        return dashboardOverviewService.getOverview();
    }
}
