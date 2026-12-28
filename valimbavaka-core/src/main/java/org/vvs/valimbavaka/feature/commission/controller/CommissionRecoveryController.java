package org.vvs.valimbavaka.feature.commission.controller;

import java.util.UUID;

import jakarta.validation.Valid;

import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;

import org.vvs.valimbavaka.feature.commission.dto.CommissionRDto;
import org.vvs.valimbavaka.feature.commission.service.CommissionRecoveryService;
import org.vvs.valimbavaka.security.annotation.HasPermission;
import org.vvs.valimbavaka.shared.dto.PageQuery;
import org.vvs.valimbavaka.shared.dto.PageResponse;

/** Commissions validated, then cancelled with their operation (COM-08): the administrator settles them. */
@Tag(name = "Commissions")
@ApiResponses({
    @ApiResponse(responseCode = "401", description = "Not authenticated (UNAUTHENTICATED)"),
    @ApiResponse(responseCode = "403", description = "Missing permission (FORBIDDEN)")
})
@RestController
@RequestMapping("/api/v1/commissions")
@Validated
public class CommissionRecoveryController {

    private final CommissionRecoveryService recoveryService;

    public CommissionRecoveryController(CommissionRecoveryService recoveryService) {
        this.recoveryService = recoveryService;
    }

    @GetMapping("/to-recover")
    @Operation(summary = "Commissions validated, then cancelled, not settled yet, whatever their month")
    @ApiResponse(responseCode = "200", description = "Page of commissions, by seller")
    @ApiResponse(responseCode = "422", description = "Invalid page (VALIDATION_FAILED)")
    @HasPermission("commissions.read-all")
    public PageResponse<CommissionRDto> getToRecover(@Valid PageQuery query) {
        return recoveryService.getToRecover(query);
    }

    @PostMapping("/{id}/settlement")
    @Operation(summary = "Declares a commission to recover settled with the seller")
    @ApiResponse(responseCode = "200", description = "Commission settled")
    @ApiResponse(responseCode = "404", description = "Unknown commission (NOT_FOUND)")
    @ApiResponse(responseCode = "409", description = "Nothing to recover or already settled (CONFLICT)")
    @HasPermission("commissions.validate")
    public CommissionRDto settle(@PathVariable UUID id) {
        return recoveryService.settle(id);
    }
}
