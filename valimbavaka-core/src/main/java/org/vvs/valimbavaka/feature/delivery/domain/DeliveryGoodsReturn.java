package org.vvs.valimbavaka.feature.delivery.domain;

import java.util.UUID;

import org.jspecify.annotations.Nullable;

/**
 * What came back to the warehouse when an order failed or was cancelled (LIV-04, LIV-09).
 *
 * @param transferId recorded stock return ({@code RET-…}), {@code null} when nothing moved
 * @param extent how much of the order came back
 */
public record DeliveryGoodsReturn(@Nullable UUID transferId, Extent extent) {

    /** The goods never left the shop: the stock does not move. */
    public static final DeliveryGoodsReturn NOT_LEFT = new DeliveryGoodsReturn(null, Extent.NOT_LEFT);

    /** Part of the order found in the delivery location. */
    public enum Extent {
        COMPLETE,
        PARTIAL,
        NOTHING_HELD,
        NOT_LEFT
    }

    /** End of the journal line, e.g. {@code 2 article(s) remis en stock}. */
    public String describe(int articleCount) {
        return switch (extent) {
            case COMPLETE -> "%d article(s) remis en stock".formatted(articleCount);
            case PARTIAL -> "retour partiel, seules les quantités présentes à la livraison sont remises en stock";
            case NOTHING_HELD -> "rien à remettre en stock, les articles n'étaient pas à la livraison";
            case NOT_LEFT -> "articles non partis, stock inchangé";
        };
    }
}
