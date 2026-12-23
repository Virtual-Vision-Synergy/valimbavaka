package org.vvs.valimbavaka.shared.excel.web;

import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.List;

import org.jspecify.annotations.Nullable;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/** Période imprimée sous le titre du PDF, lue dans les paramètres {@code from} et {@code to}, ou {@code month}. */
final class ExportPeriod {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter MONTH = DateTimeFormatter.ofPattern("MM/yyyy");

    private ExportPeriod() {}

    static List<String> ofCurrentRequest() {
        if (!(RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attributes)) {
            return List.of();
        }
        var request = attributes.getRequest();
        return describe(request.getParameter("from"), request.getParameter("to"), request.getParameter("month"));
    }

    /** Vide sans période : une valeur illisible a déjà été refusée par le contrôleur, ou ne lui sert pas. */
    static List<String> describe(@Nullable String from, @Nullable String to, @Nullable String month) {
        try {
            if (isPresent(from) && isPresent(to)) {
                return List.of(between(LocalDate.parse(from), LocalDate.parse(to)));
            }
            return isPresent(month) ? List.of("Mois : " + MONTH.format(YearMonth.parse(month))) : List.of();
        } catch (DateTimeException e) {
            return List.of();
        }
    }

    private static String between(LocalDate from, LocalDate to) {
        return from.equals(to)
                ? "Période : " + DATE.format(from)
                : "Période : du %s au %s".formatted(DATE.format(from), DATE.format(to));
    }

    private static boolean isPresent(@Nullable String value) {
        return value != null && !value.isBlank();
    }
}
