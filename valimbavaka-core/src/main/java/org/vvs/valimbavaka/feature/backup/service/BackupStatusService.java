package org.vvs.valimbavaka.feature.backup.service;

import org.vvs.valimbavaka.feature.backup.dto.BackupStatusRDto;

public interface BackupStatusService {

    /** Age of the last backups, read from the names and dates of the files: no backup is ever opened. */
    BackupStatusRDto getStatus();
}
