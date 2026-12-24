package org.vvs.valimbavaka.feature.day.exception;

import java.io.Serial;

import org.springframework.http.HttpStatus;

import org.vvs.valimbavaka.core.exception.BusinessException;

/** Saisie faite un autre jour et envoyée après coup (409 LATE_ENTRY, SYS-17) : rien n'est enregistré sans accord. */
public class LateEntryException extends BusinessException {

    @Serial
    private static final long serialVersionUID = 1L;

    public LateEntryException(String message) {
        super(HttpStatus.CONFLICT, "LATE_ENTRY", message);
    }
}
