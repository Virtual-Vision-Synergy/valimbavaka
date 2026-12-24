package org.vvs.valimbavaka.feature.user.service.impl;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import org.jspecify.annotations.Nullable;

import org.vvs.valimbavaka.feature.user.domain.Role;
import org.vvs.valimbavaka.feature.user.domain.SellerTerms;
import org.vvs.valimbavaka.feature.user.domain.User;
import org.vvs.valimbavaka.feature.user.domain.UserProfile;
import org.vvs.valimbavaka.shared.text.FrenchNumbers;

/** What an update changes on an account, in words for the journal (JR-10): an unchanged form leaves no trace. */
final class UserChanges {

    private final List<String> changes = new ArrayList<>();

    private UserChanges() {}

    /** Compares the account as it is, before the update, with what is asked. */
    static UserChanges between(User user, UserProfile profile, Role role, SellerTerms terms, boolean active) {
        var found = new UserChanges();
        found.add("email", user.getEmail(), User.normalizeEmail(profile.email()));
        found.add(
                "nom",
                user.getFirstName() + " " + user.getLastName(),
                profile.firstName().strip() + " " + profile.lastName().strip());
        found.add("rôle", label(user.getRole()), label(role));
        if (!Objects.equals(user.getSalesChannelId(), terms.salesChannelId())) {
            found.changes.add("canal de vente modifié");
        }
        found.add("commission", rate(user.getCommissionRate()), rate(terms.commissionRate()));
        found.add("statut", status(user.isActive()), status(active));
        var target = SellerTermsChanges.targetChange(user.getMonthlyTarget(), terms);
        if (!target.isEmpty()) {
            found.changes.add(target);
        }
        return found;
    }

    boolean isEmpty() {
        return changes.isEmpty();
    }

    /** E.g. {@code rôle : Vendeuse → Livreur · commission : 4 % → aucune}. */
    String describe() {
        return String.join(" · ", changes);
    }

    private void add(String name, String before, String after) {
        if (!before.equals(after)) {
            changes.add("%s : %s → %s".formatted(name, before, after));
        }
    }

    private static String label(Role role) {
        var description = role.getDescription();
        return description == null ? role.getName().name() : description;
    }

    private static String rate(@Nullable BigDecimal rate) {
        return rate == null ? "aucune" : FrenchNumbers.number(rate) + " %";
    }

    private static String status(boolean active) {
        return active ? "actif" : "désactivé";
    }
}
