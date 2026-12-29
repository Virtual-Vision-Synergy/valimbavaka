package org.vvs.valimbavaka.feature.salonservice.controller;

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
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;

import org.vvs.valimbavaka.feature.salonservice.dto.ServiceCancellationWDto;
import org.vvs.valimbavaka.feature.salonservice.dto.ServiceRecordRDto;
import org.vvs.valimbavaka.feature.salonservice.dto.ServiceRecordWDto;
import org.vvs.valimbavaka.feature.salonservice.service.ServiceCancellationService;
import org.vvs.valimbavaka.feature.salonservice.service.ServiceRecordService;
import org.vvs.valimbavaka.security.annotation.HasPermission;
import org.vvs.valimbavaka.security.idempotency.IdempotencyFilter;
import org.vvs.valimbavaka.shared.dto.PageQuery;
import org.vvs.valimbavaka.shared.dto.PageResponse;

/**
 * Performed salon services (SRV-02): read with {@code services.read}, recorded with {@code service-records.create},
 * cancelled by the administrator with {@code service-records.cancel} (SRV-05); the day history of the connected account is {@code GET /mine} (SRV-03).
 */
@Tag(name = "Service records")
@ApiResponses({
    @ApiResponse(responseCode = "400", description = "Malformed request (MALFORMED_REQUEST)"),
    @ApiResponse(responseCode = "401", description = "Not authenticated (UNAUTHENTICATED)"),
    @ApiResponse(responseCode = "403", description = "Missing permission (FORBIDDEN)")
})
@RestController
@RequestMapping("/api/v1/service-records")
@Validated
public class ServiceRecordController {

    private final ServiceRecordService serviceRecordService;
    private final ServiceCancellationService serviceCancellationService;

    public ServiceRecordController(
            ServiceRecordService serviceRecordService, ServiceCancellationService serviceCancellationService) {
        this.serviceRecordService = serviceRecordService;
        this.serviceCancellationService = serviceCancellationService;
    }

    @GetMapping
    @Operation(summary = "Paged list of performed salon services, most recent first, of one day or of all")
    @ApiResponse(responseCode = "200", description = "Page of performed services")
    @HasPermission("services.read")
    public PageResponse<ServiceRecordRDto> getServiceRecords(
            @Valid PageQuery query,
            @Parameter(description = "Business day, yyyy-MM-dd (every day by default)")
                    @RequestParam(required = false)
                    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
                    @Nullable
                    LocalDate date) {
        return serviceRecordService.getServiceRecords(query, date);
    }

    @GetMapping("/mine")
    @Operation(
            summary = "Services performed by the connected account on one day, most recent first",
            description = "Day in Madagascar time (Indian/Antananarivo), today by default; search is not applied.")
    @ApiResponse(responseCode = "200", description = "Page of the connected account's performed services")
    @HasPermission("services.read")
    public PageResponse<ServiceRecordRDto> getMyServiceRecords(
            @Valid PageQuery query,
            @Parameter(description = "Business day, yyyy-MM-dd (today by default)")
                    @RequestParam(required = false)
                    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
                    @Nullable
                    LocalDate date) {
        return serviceRecordService.getMyServiceRecords(query, date);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Performed salon service")
    @ApiResponse(responseCode = "200", description = "Performed service")
    @ApiResponse(responseCode = "404", description = "Performed service not found (NOT_FOUND)")
    @HasPermission("services.read")
    public ServiceRecordRDto getServiceRecordById(@PathVariable UUID id) {
        return serviceRecordService.getServiceRecordById(id);
    }

    @PostMapping
    @Operation(summary = "Records a performed salon service: its products leave the salon stock")
    @ApiResponse(responseCode = "201", description = "Performed service recorded")
    @ApiResponse(responseCode = "404", description = "Salon service or article not found (NOT_FOUND)")
    @ApiResponse(responseCode = "409", description = "Insufficient salon stock or day not open (CONFLICT)")
    @ApiResponse(responseCode = "422", description = "Invalid data or inactive service (VALIDATION_FAILED)")
    @HasPermission("service-records.create")
    public ResponseEntity<ServiceRecordRDto> recordService(
            @Valid @RequestBody ServiceRecordWDto request,
            @RequestHeader(name = IdempotencyFilter.KEY_HEADER, required = false) @Nullable UUID requestKey) {
        var created = serviceRecordService.recordService(request, requestKey);
        return ResponseEntity.created(URI.create("/api/v1/service-records/" + created.id()))
                .body(created);
    }

    @PostMapping("/{id}/cancellation")
    @Operation(summary = "Cancels a performed service while its day is open: stock, commission and cash are put back")
    @ApiResponse(responseCode = "200", description = "Performed service CANCELLED")
    @ApiResponse(responseCode = "404", description = "Performed service not found (NOT_FOUND)")
    @ApiResponse(responseCode = "409", description = "Already cancelled or day closed (CONFLICT)")
    @ApiResponse(responseCode = "422", description = "Missing reason (VALIDATION_FAILED)")
    @HasPermission("service-records.cancel")
    public ServiceRecordRDto cancelService(@PathVariable UUID id, @Valid @RequestBody ServiceCancellationWDto request) {
        return serviceCancellationService.cancelService(id, request.reason());
    }
}
