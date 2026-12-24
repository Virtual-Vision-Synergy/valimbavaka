package org.vvs.valimbavaka.feature.expense.service.impl;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.AuditorAware;
import org.springframework.stereotype.Component;

import org.vvs.valimbavaka.core.exception.BusinessException;
import org.vvs.valimbavaka.core.exception.UnauthorizedException;
import org.vvs.valimbavaka.feature.expense.domain.ExpenseCategory;
import org.vvs.valimbavaka.feature.expense.domain.ExpenseDraft;
import org.vvs.valimbavaka.feature.expense.domain.ExpensePayment;
import org.vvs.valimbavaka.feature.expense.dto.ExpenseWDto;
import org.vvs.valimbavaka.feature.expense.service.ExpenseService;
import org.vvs.valimbavaka.feature.referential.dto.StockLocationRDto;
import org.vvs.valimbavaka.feature.referential.service.ReferentialService;
import org.vvs.valimbavaka.security.AuthenticatedUserLoader;
import org.vvs.valimbavaka.shared.dto.PageQuery;

/** Rules of an expense (DEP-01) checked before anything is written or read. */
@Component
class ExpensePolicy {

    /** Points of sale counted at the closing (JR-06): the warehouse has no till. */
    private static final Set<String> TILL_CODES = Set.of("STORE", "DELIVERY", "TRADE_SHOW");

    private static final PageQuery ALL = new PageQuery(1, 100, null, "code", null);

    private final ReferentialService referentialService;
    private final AuthenticatedUserLoader authenticatedUserLoader;
    private final AuditorAware<UUID> auditorAware;

    ExpensePolicy(
            ReferentialService referentialService,
            AuthenticatedUserLoader authenticatedUserLoader,
            AuditorAware<UUID> auditorAware) {
        this.referentialService = referentialService;
        this.authenticatedUserLoader = authenticatedUserLoader;
        this.auditorAware = auditorAware;
    }

    /** Active points of sale having a till: their label by id. */
    Map<UUID, String> tills() {
        return referentialService.getStockLocations(ALL).items().stream()
                .filter(location -> TILL_CODES.contains(location.code()))
                .collect(Collectors.toMap(StockLocationRDto::id, StockLocationRDto::label));
    }

    ExpenseDraft draft(ExpenseWDto request, LocalDate businessDate) {
        if (!tills().containsKey(request.stockLocationId())) {
            throw new BusinessException("Choisissez une caisse active : boutique, livraison ou salon.");
        }
        var beneficiary = text(request.beneficiary());
        if (request.category() == ExpenseCategory.WITHDRAWAL) {
            checkWithdrawal(request.paymentMethod(), beneficiary);
        }
        var content = new ExpenseDraft.Content(
                request.amount(),
                request.category(),
                request.paymentMethod(),
                request.reason().strip(),
                beneficiary);
        return new ExpenseDraft(businessDate, request.stockLocationId(), authorName(), content);
    }

    /** Only cash leaves the till, and the closing must tell who has it (DEP-02). */
    private static void checkWithdrawal(ExpensePayment paymentMethod, @Nullable String beneficiary) {
        if (paymentMethod != ExpensePayment.CASH) {
            throw new BusinessException("Un décaissement se fait en espèces.");
        }
        if (beneficiary == null) {
            throw new BusinessException("Dites à qui l'argent est remis.");
        }
    }

    void checkPeriod(LocalDate from, LocalDate to) {
        if (from.isAfter(to)) {
            throw new BusinessException("La date de début doit précéder la date de fin.");
        }
        if (ChronoUnit.DAYS.between(from, to) >= ExpenseService.MAX_PERIOD_DAYS) {
            throw new BusinessException(
                    "La période des dépenses ne peut pas dépasser %d jours.".formatted(ExpenseService.MAX_PERIOD_DAYS));
        }
    }

    private String authorName() {
        return auditorAware
                .getCurrentAuditor()
                .flatMap(authenticatedUserLoader::findById)
                .map(user -> user.firstName() + " " + user.lastName())
                .orElseThrow(() -> new UnauthorizedException("Une session active est requise."));
    }

    private static @Nullable String text(@Nullable String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }
}
