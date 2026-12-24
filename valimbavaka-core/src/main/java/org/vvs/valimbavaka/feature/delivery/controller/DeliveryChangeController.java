package org.vvs.valimbavaka.feature.delivery.controller;

import java.util.UUID;

import jakarta.validation.Valid;

import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;

import org.vvs.valimbavaka.feature.delivery.dto.DeliveryCancellationWDto;
import org.vvs.valimbavaka.feature.delivery.dto.DeliveryOrderRDto;
import org.vvs.valimbavaka.feature.delivery.dto.DeliveryOrderUpdateWDto;
import org.vvs.valimbavaka.feature.delivery.service.DeliveryChangeService;
import org.vvs.valimbavaka.security.annotation.HasPermission;

/** Order that has not left yet (LIV-09): the administrator changes its round, address or phone, or cancels it. */
@Tag(name = "Deliveries")
@ApiResponses({
    @ApiResponse(responseCode = "400", description = "Malformed request (MALFORMED_REQUEST)"),
    @ApiResponse(responseCode = "401", description = "Not authenticated (UNAUTHENTICATED)"),
    @ApiResponse(responseCode = "403", description = "Missing permission (FORBIDDEN)"),
    @ApiResponse(responseCode = "404", description = "Order not found (NOT_FOUND)"),
    @ApiResponse(responseCode = "409", description = "Order no longer to prepare, or changed meanwhile (CONFLICT)"),
    @ApiResponse(responseCode = "422", description = "Invalid data (VALIDATION_FAILED)")
})
@RestController
@RequestMapping("/api/v1/deliveries")
@Validated
public class DeliveryChangeController {

    private final DeliveryChangeService deliveryChangeService;

    public DeliveryChangeController(DeliveryChangeService deliveryChangeService) {
        this.deliveryChangeService = deliveryChangeService;
    }

    @PutMapping("/{id}")
    @Operation(summary = "Changes the driver, day, address and phone of an order that has not left yet")
    @ApiResponse(responseCode = "200", description = "Order changed, at the end of its round if the round changed")
    @HasPermission("deliveries.update")
    public DeliveryOrderRDto updateOrder(@PathVariable UUID id, @Valid @RequestBody DeliveryOrderUpdateWDto request) {
        return deliveryChangeService.updateOrder(id, request);
    }

    @PostMapping("/{id}/cancel")
    @Operation(summary = "Cancels an order that has not left yet, with its reason")
    @ApiResponse(responseCode = "200", description = "Order CANCELLED; the articles that had left are returned")
    @HasPermission("deliveries.cancel")
    public DeliveryOrderRDto cancelOrder(@PathVariable UUID id, @Valid @RequestBody DeliveryCancellationWDto request) {
        return deliveryChangeService.cancelOrder(id, request);
    }
}
