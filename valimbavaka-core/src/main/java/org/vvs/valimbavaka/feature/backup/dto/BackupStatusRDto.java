package org.vvs.valimbavaka.feature.backup.dto;

import java.time.Instant;

import org.jspecify.annotations.Nullable;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "État des sauvegardes de la base")
public record BackupStatusRDto(
        @Schema(description = "Dernière sauvegarde complète, nulle si aucune n'est trouvée") @Nullable
        Instant lastBackupAt,

        @Schema(description = "Vrai si la dernière sauvegarde est trop ancienne ou absente")
        boolean backupLate,

        @Schema(description = "Dernière copie dans le deuxième dossier (Drive, clé USB)") @Nullable
        Instant lastCopyAt,

        @Schema(description = "Vrai si un deuxième dossier est prévu et que sa copie est trop ancienne ou absente")
        boolean copyLate) {}
