package org.vvs.valimbavaka.feature.backup.config;

import java.nio.file.Path;
import java.time.Duration;

import org.jspecify.annotations.Nullable;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Backups of the database, written by the {@code backup} container and only watched here (SYS-20).
 *
 * @param directory  folder of the backups, mounted read-only ({@code BACKUP_WATCH_DIR}); blank: nothing is watched
 * @param secondCopy second folder of the backups ({@code BACKUP_SECOND_DIR}); blank: no second copy is expected
 * @param maxAge     beyond this age, the administrator is warned
 */
@ConfigurationProperties(prefix = "vvs.backup")
public record BackupProperties(
        @Nullable String directory,
        @Nullable String secondCopy,
        @DefaultValue("24h") Duration maxAge) {

    /** The watched folder, or {@code null} on a computer without backups (development, tests). */
    public @Nullable Path directoryOrNull() {
        return directory == null || directory.isBlank() ? null : Path.of(directory.strip());
    }

    public boolean expectsSecondCopy() {
        return secondCopy != null && !secondCopy.isBlank();
    }
}
