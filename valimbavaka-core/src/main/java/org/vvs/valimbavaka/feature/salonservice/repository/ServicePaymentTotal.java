package org.vvs.valimbavaka.feature.salonservice.repository;

import java.math.BigDecimal;

import org.vvs.valimbavaka.feature.salonservice.domain.ServicePayment;

/** Sum of the services of a period paid with one method (SRV-05). */
public record ServicePaymentTotal(ServicePayment paymentMethod, BigDecimal amount) {}
