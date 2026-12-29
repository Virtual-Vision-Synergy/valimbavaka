package org.vvs.valimbavaka.feature.backup.service.impl;

import java.io.IOException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;

import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import org.vvs.valimbavaka.feature.backup.config.BackupProperties;
import org.vvs.valimbavaka.feature.backup.dto.BackupStatusRDto;
import org.vvs.valimbavaka.feature.backup.service.BackupStatusService;

@Service
@Transactional(readOnly = true)
public class BackupStatusServiceImpl implements BackupStatusService {

    /** Names written by {@code deploy/docker-compose.backup.yml}. */
    private static final String BACKUP_FILES = "auto-*.sql.gz";

    private static final String SECOND_COPY_MARKER = "deuxieme-copie.txt";
    private static final Logger LOG = LoggerFactory.getLogger(BackupStatusServiceImpl.class);

    private final BackupProperties properties;
    private final Clock clock;

    public BackupStatusServiceImpl(BackupProperties properties, Clock clock) {
        this.properties = properties;
        this.clock = clock;
    }

    @Override
    public BackupStatusRDto getStatus() {
        Path directory = properties.directoryOrNull();
        if (directory == null) {
            return new BackupStatusRDto(null, false, null, false);
        }
        Instant lastBackup = lastWritten(directory, BACKUP_FILES);
        if (!properties.expectsSecondCopy()) {
            return new BackupStatusRDto(lastBackup, isLate(lastBackup), null, false);
        }
        Instant lastCopy = lastWritten(directory, SECOND_COPY_MARKER);
        return new BackupStatusRDto(lastBackup, isLate(lastBackup), lastCopy, isLate(lastCopy));
    }

    private boolean isLate(@Nullable Instant written) {
        return written == null || written.isBefore(clock.instant().minus(properties.maxAge()));
    }

    /** An unreadable folder counts as no backup at all: better a warning too many than a silent loss. */
    private static @Nullable Instant lastWritten(Path directory, String fileNames) {
        Instant last = null;
        try (DirectoryStream<Path> files = Files.newDirectoryStream(directory, fileNames)) {
            for (Path file : files) {
                Instant written = Files.getLastModifiedTime(file).toInstant();
                last = last == null || written.isAfter(last) ? written : last;
            }
        } catch (IOException e) {
            LOG.warn("Dossier des sauvegardes illisible : {}", e.toString());
        }
        return last;
    }
}
