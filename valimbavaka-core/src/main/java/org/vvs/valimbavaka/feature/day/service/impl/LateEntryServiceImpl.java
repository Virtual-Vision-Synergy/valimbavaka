package org.vvs.valimbavaka.feature.day.service.impl;

import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import org.vvs.valimbavaka.core.exception.ConflictException;
import org.vvs.valimbavaka.feature.day.exception.LateEntryException;
import org.vvs.valimbavaka.feature.day.repository.BusinessDayRepository;
import org.vvs.valimbavaka.feature.day.service.LateEntryService;
import org.vvs.valimbavaka.feature.journal.domain.JournalAction;
import org.vvs.valimbavaka.feature.journal.service.JournalService;

/**
 * {@inheritDoc}
 */
@Service
@Transactional(readOnly = true)
public class LateEntryServiceImpl implements LateEntryService {

    private static final String RESOURCE_TYPE = "SYNC_ENTRY";
    private static final DateTimeFormatter ENTRY_TIME = DateTimeFormatter.ofPattern("dd/MM/yyyy 'à' HH:mm");

    private final BusinessDayRepository dayRepository;
    private final DayOpeningPolicy policy;
    private final JournalService journalService;

    public LateEntryServiceImpl(
            BusinessDayRepository dayRepository, DayOpeningPolicy policy, JournalService journalService) {
        this.dayRepository = dayRepository;
        this.policy = policy;
        this.journalService = journalService;
    }

    /** Une date future vient d'un poste mal réglé, pas d'une coupure : la saisie passe comme une saisie du jour. */
    @Override
    public void checkOperation(Instant enteredAt, boolean accepted) {
        var today = policy.today();
        var enteredOn = dateOf(enteredAt);
        if (enteredOn.isEqual(today) && isClosed(today)) {
            throw new ConflictException(("Saisie du %s : la journée est déjà clôturée, elle n'y est pas comptée. "
                            + "Prévenez l'administrateur, puis renvoyez-la demain ou abandonnez-la.")
                    .formatted(timeOf(enteredAt)));
        }
        if (enteredOn.isBefore(today) && !accepted) {
            var reason = isClosed(enteredOn) ? "cette journée est déjà clôturée" : "cette journée est passée";
            throw new LateEntryException(("Saisie du %s : %s, rien n'a été enregistré. "
                            + "Vous pouvez la compter sur la journée d'aujourd'hui (%s) ou l'abandonner.")
                    .formatted(timeOf(enteredAt), reason, format(today)));
        }
    }

    @Override
    public void checkDayStep(Instant enteredAt) {
        if (dateOf(enteredAt).isBefore(policy.today())) {
            throw new LateEntryException(
                    ("Saisie du %s : cette étape concernait une autre journée, rien n'a été enregistré. "
                                    + "Abandonnez-la, puis refaites-la depuis l'écran Clôture en choisissant la journée.")
                            .formatted(timeOf(enteredAt)));
        }
    }

    @Override
    @Transactional
    public void traceAccepted(UUID entryKey, Instant enteredAt) {
        var today = policy.today();
        if (dateOf(enteredAt).isBefore(today)) {
            var description = "Saisie du %s envoyée après une coupure, comptée sur la journée du %s"
                    .formatted(timeOf(enteredAt), format(today));
            journalService.record(JournalAction.CREATE, RESOURCE_TYPE, entryKey, description);
        }
    }

    private boolean isClosed(LocalDate date) {
        return dayRepository
                .findByBusinessDate(date)
                .filter(day -> !day.isOpen())
                .isPresent();
    }

    private static LocalDate dateOf(Instant instant) {
        return LocalDate.ofInstant(instant, DayOpeningPolicy.BUSINESS_ZONE);
    }

    private static String timeOf(Instant instant) {
        return ENTRY_TIME.format(instant.atZone(DayOpeningPolicy.BUSINESS_ZONE));
    }

    private static String format(LocalDate date) {
        return DayOpeningPolicy.DATE_FORMAT.format(date);
    }
}
