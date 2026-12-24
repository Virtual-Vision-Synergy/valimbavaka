package org.vvs.valimbavaka.feature.salonservice.service;

import java.time.LocalDate;
import java.util.List;

import org.vvs.valimbavaka.feature.salonservice.dto.ServicePaymentTotalRDto;

/** Money of the salon services (SRV-05), read by the closing (JR-06). */
public interface ServicePaymentService {

    /**
     * Amounts of the services of the business day, by payment method, in the shop till. Cancelled services and services
     * recorded before the payment method existed are left out.
     */
    List<ServicePaymentTotalRDto> getPaymentTotals(LocalDate day);
}
