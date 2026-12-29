package org.vvs.valimbavaka.feature.backup.service.impl;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import org.vvs.valimbavaka.feature.backup.config.BackupProperties;
import org.vvs.valimbavaka.feature.backup.dto.BackupStatusRDto;

/** SYS-20: age of the backups, read from the folder shared with the backup container. */
class BackupStatusServiceImplTest {

    private static final Instant NOW = Instant.parse("2026-12-29T14:00:00Z");
    private static final String SECOND_FOLDER = "/mnt/c/copies";

    @TempDir
    Path folder;

    @Test
    void getStatus_noFolderConfigured_warnsAboutNothing() {
        BackupStatusRDto status = sut(" ", SECOND_FOLDER).getStatus();

        assertThat(status).isEqualTo(new BackupStatusRDto(null, false, null, false));
    }

    @Test
    void getStatus_severalBackups_keepsTheMostRecent() throws IOException {
        write("auto-20261228-1700.sql.gz", Duration.ofHours(24));
        write("auto-20261229-1630.sql.gz", Duration.ofMinutes(30));

        BackupStatusRDto status = sut(folder.toString(), "").getStatus();

        assertThat(status).isEqualTo(new BackupStatusRDto(NOW.minus(Duration.ofMinutes(30)), false, null, false));
    }

    @Test
    void getStatus_exactlyOneDayOld_isNotLateYet() throws IOException {
        write("auto-20261228-1700.sql.gz", Duration.ofHours(24));

        assertThat(sut(folder.toString(), "").getStatus().backupLate()).isFalse();
    }

    @Test
    void getStatus_moreThanOneDayOld_isLate() throws IOException {
        write("auto-20261228-1659.sql.gz", Duration.ofHours(24).plusSeconds(1));

        assertThat(sut(folder.toString(), "").getStatus().backupLate()).isTrue();
    }

    @Test
    void getStatus_onlyUnfinishedOrDeploymentFiles_isLate() throws IOException {
        write("auto-20261229-1630.sql.gz.tmp", Duration.ZERO);
        write("avant-v2.0.0-20261229-163000.sql.gz", Duration.ZERO);

        BackupStatusRDto status = sut(folder.toString(), "").getStatus();

        assertThat(status.lastBackupAt()).isNull();
        assertThat(status.backupLate()).isTrue();
    }

    @Test
    void getStatus_missingFolder_isLate() {
        assertThat(sut(folder.resolve("absent").toString(), "").getStatus().backupLate())
                .isTrue();
    }

    @Test
    void getStatus_secondCopyStopped_warnsAboutTheCopyOnly() throws IOException {
        write("auto-20261229-1630.sql.gz", Duration.ofMinutes(30));
        write("deuxieme-copie.txt", Duration.ofDays(3));

        BackupStatusRDto status = sut(folder.toString(), SECOND_FOLDER).getStatus();

        assertThat(status.backupLate()).isFalse();
        assertThat(status.lastCopyAt()).isEqualTo(NOW.minus(Duration.ofDays(3)));
        assertThat(status.copyLate()).isTrue();
    }

    private static BackupStatusServiceImpl sut(String directory, String secondCopy) {
        BackupProperties properties = new BackupProperties(directory, secondCopy, Duration.ofHours(24));
        return new BackupStatusServiceImpl(properties, Clock.fixed(NOW, ZoneOffset.UTC));
    }

    private void write(String name, Duration age) throws IOException {
        Path file = Files.writeString(folder.resolve(name), "x");
        Files.setLastModifiedTime(file, FileTime.from(NOW.minus(age)));
    }
}
