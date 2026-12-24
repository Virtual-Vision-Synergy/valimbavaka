package org.vvs.valimbavaka.feature.sync.controller;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;

import org.vvs.valimbavaka.feature.sync.dto.DiscardedEntryWDto;
import org.vvs.valimbavaka.feature.sync.service.DiscardedEntryService;
import org.vvs.valimbavaka.security.annotation.HasPermission;

/** Trace des saisies abandonnées sur un poste (SYS-17) : la personne connectée est lue dans le jeton. */
@Tag(name = "Synchronisation")
@RestController
@RequestMapping("/api/v1/sync/discards")
@Validated
public class DiscardedEntryController {

    private final DiscardedEntryService discardedEntryService;

    public DiscardedEntryController(DiscardedEntryService discardedEntryService) {
        this.discardedEntryService = discardedEntryService;
    }

    @PostMapping
    @Operation(summary = "Traces in the journal an entry given up on a device before it was recorded")
    @ApiResponse(responseCode = "204", description = "Traced")
    @ApiResponse(responseCode = "401", description = "Not authenticated (UNAUTHENTICATED)")
    @ApiResponse(responseCode = "403", description = "Missing permission (FORBIDDEN)")
    @ApiResponse(responseCode = "422", description = "Invalid data (VALIDATION_FAILED)")
    @HasPermission("sync.discard")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void traceDiscard(@Valid @RequestBody DiscardedEntryWDto entry) {
        discardedEntryService.trace(entry);
    }
}
