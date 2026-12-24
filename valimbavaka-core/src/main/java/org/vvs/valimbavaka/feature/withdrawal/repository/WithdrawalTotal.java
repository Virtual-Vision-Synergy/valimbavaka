package org.vvs.valimbavaka.feature.withdrawal.repository;

import java.math.BigDecimal;
import java.util.UUID;

/** Validated withdrawals of the till of one location. */
public record WithdrawalTotal(UUID stockLocationId, long count, BigDecimal amount) {}
