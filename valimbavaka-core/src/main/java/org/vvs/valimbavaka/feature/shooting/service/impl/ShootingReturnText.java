package org.vvs.valimbavaka.feature.shooting.service.impl;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

import org.vvs.valimbavaka.feature.shooting.domain.Shooting;
import org.vvs.valimbavaka.feature.shooting.domain.ShootingItem;
import org.vvs.valimbavaka.feature.shooting.domain.ShootingSettlement;
import org.vvs.valimbavaka.shared.text.FrenchNumbers;

/** Journal line of a return (SRV-05): what came back, broke or got lost, article by article. */
final class ShootingReturnText {

    private ShootingReturnText() {}

    /** E.g. {@code Retour shooting SHO-0042, sortie terminée : Savon noir 2 rendu(s), 1 cassé(s)}. */
    static String of(Shooting shooting, List<ShootingSettlement> settlements) {
        Map<UUID, String> names = shooting.getItems().stream()
                .collect(Collectors.toMap(ShootingItem::getArticleId, ShootingItem::getArticleName));
        var details = settlements.stream()
                .map(settlement -> names.get(settlement.articleId()) + " " + quantities(settlement))
                .collect(Collectors.joining(" ; "));
        var end = shooting.isSettled() ? "sortie terminée" : "il reste des articles dehors";
        // The end comes first: the journal shortens a very long text
        return "Retour shooting %s, %s : %s".formatted(shooting.getNumber(), end, details);
    }

    private static String quantities(ShootingSettlement settlement) {
        var parts = new ArrayList<String>();
        add(parts, settlement.returned(), "rendu(s)");
        add(parts, settlement.broken(), "cassé(s)");
        add(parts, settlement.lost(), "perdu(s)");
        return String.join(", ", parts);
    }

    private static void add(List<String> parts, BigDecimal quantity, String label) {
        if (quantity.signum() > 0) {
            parts.add(FrenchNumbers.number(quantity) + " " + label);
        }
    }
}
