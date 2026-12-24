package org.vvs.valimbavaka.feature.salonservice.dto;

import java.math.BigDecimal;
import java.util.UUID;

import org.vvs.valimbavaka.feature.salonservice.domain.ServicePayment;

/** Amount of the salon services of a business day paid with one method, in the till that holds it (SRV-05). */
public record ServicePaymentTotalRDto(UUID stockLocationId, ServicePayment paymentMethod, BigDecimal amount) {}
