package org.vvs.valimbavaka.feature.backup.controller;

import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;

import org.vvs.valimbavaka.feature.backup.dto.BackupStatusRDto;
import org.vvs.valimbavaka.feature.backup.service.BackupStatusService;
import org.vvs.valimbavaka.security.annotation.HasPermission;

/** Consultation seule : aucune sauvegarde n'est téléchargée, lancée ou supprimée depuis l'application. */
@Tag(name = "Sauvegardes")
@ApiResponses({
    @ApiResponse(responseCode = "401", description = "Non authentifié (UNAUTHENTICATED)"),
    @ApiResponse(responseCode = "403", description = "Permission manquante (FORBIDDEN)")
})
@RestController
@RequestMapping("/api/v1/backups")
@Validated
public class BackupController {

    private final BackupStatusService backupStatusService;

    public BackupController(BackupStatusService backupStatusService) {
        this.backupStatusService = backupStatusService;
    }

    @GetMapping("/status")
    @Operation(summary = "Date de la dernière sauvegarde et retard éventuel")
    @ApiResponse(responseCode = "200", description = "État des sauvegardes")
    @HasPermission("backups.read")
    public BackupStatusRDto getStatus() {
        return backupStatusService.getStatus();
    }
}
