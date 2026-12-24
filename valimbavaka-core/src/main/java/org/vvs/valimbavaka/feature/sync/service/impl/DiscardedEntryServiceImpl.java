package org.vvs.valimbavaka.feature.sync.service.impl;

import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import org.vvs.valimbavaka.feature.journal.domain.JournalAction;
import org.vvs.valimbavaka.feature.journal.service.JournalService;
import org.vvs.valimbavaka.feature.sync.dto.DiscardedEntryWDto;
import org.vvs.valimbavaka.feature.sync.service.DiscardedEntryService;

/**
 * {@inheritDoc}
 */
@Service
@Transactional(readOnly = true)
public class DiscardedEntryServiceImpl implements DiscardedEntryService {

    private static final String RESOURCE_TYPE = "SYNC_ENTRY";
    private static final DateTimeFormatter ENTRY_TIME =
            DateTimeFormatter.ofPattern("dd/MM/yyyy 'à' HH:mm").withZone(ZoneId.of("Indian/Antananarivo"));

    private final JournalService journalService;

    public DiscardedEntryServiceImpl(JournalService journalService) {
        this.journalService = journalService;
    }

    @Override
    @Transactional
    public void trace(DiscardedEntryWDto entry) {
        var author = entry.enteredBy() == null || entry.enteredBy().isBlank() ? "" : " par " + entry.enteredBy();
        var description = "Saisie abandonnée sur un poste, jamais enregistrée : %s (faite le %s%s)"
                .formatted(entry.summary(), ENTRY_TIME.format(entry.enteredAt()), author);
        journalService.record(JournalAction.DELETE, RESOURCE_TYPE, entry.entryKey(), description);
    }
}
