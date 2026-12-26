package org.vvs.valimbavaka.feature.withdrawal.domain;

import java.math.BigDecimal;
import java.time.Instant;

/** What the administrator says of a prepared withdrawal (DEP-04): how much was received, by whom, and when. */
public record WithdrawalReceipt(BigDecimal received, String beneficiary, String confirmedByName, Instant at) {}
