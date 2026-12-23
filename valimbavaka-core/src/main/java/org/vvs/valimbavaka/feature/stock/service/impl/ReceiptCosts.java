package org.vvs.valimbavaka.feature.stock.service.impl;

import java.math.BigDecimal;
import java.util.List;

import org.jspecify.annotations.Nullable;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

import org.vvs.valimbavaka.core.exception.BusinessException;
import org.vvs.valimbavaka.feature.article.dto.ArticleRDto;
import org.vvs.valimbavaka.feature.stock.repository.ArticleUnitCost;
import org.vvs.valimbavaka.feature.stock.repository.SupplierReceiptRepository;

/**
 * Unit cost kept on a receipt line (STK-06): the entered one with {@code stocks.cost} (administrator). Without it
 * (seller) the entered cost is ignored: the cost of the article sheet applies, otherwise its last receipt cost.
 */
@Component
class ReceiptCosts {

    static final String ENTER_COST = "stocks.cost";

    private final SupplierReceiptRepository supplierReceiptRepository;

    ReceiptCosts(SupplierReceiptRepository supplierReceiptRepository) {
        this.supplierReceiptRepository = supplierReceiptRepository;
    }

    /** 422 if the administrator gave no cost, or if no cost is known for the article received by a seller. */
    BigDecimal resolve(ArticleRDto article, @Nullable BigDecimal entered) {
        if (mayEnterCost()) {
            if (entered == null) {
                throw new BusinessException("Le coût unitaire est obligatoire : " + label(article));
            }
            return entered;
        }
        return article.cost() != null ? article.cost() : lastCost(article);
    }

    private BigDecimal lastCost(ArticleRDto article) {
        return supplierReceiptRepository.findLastUnitCosts(List.of(article.id())).stream()
                .findFirst()
                .map(ArticleUnitCost::unitCost)
                .orElseThrow(() -> new BusinessException(
                        "%s n'a pas de coût d'achat : l'administrateur doit le renseigner sur la fiche article."
                                .formatted(label(article))));
    }

    private static String label(ArticleRDto article) {
        return article.code() + " · " + article.name();
    }

    private static boolean mayEnterCost() {
        var authentication = SecurityContextHolder.getContext().getAuthentication();
        return authentication != null
                && authentication.getAuthorities().stream()
                        .anyMatch(authority -> ENTER_COST.equals(authority.getAuthority()));
    }
}
