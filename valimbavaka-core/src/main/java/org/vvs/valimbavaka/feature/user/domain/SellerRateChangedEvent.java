package org.vvs.valimbavaka.feature.user.domain;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Publié dans la transaction de la fiche quand une vendeuse reçoit un taux de commission ou en change : la feature
 * {@code commission} date le taux (COM-05) sans que les utilisateurs dépendent d'elle.
 */
public record SellerRateChangedEvent(UUID sellerId, BigDecimal rate) {}
