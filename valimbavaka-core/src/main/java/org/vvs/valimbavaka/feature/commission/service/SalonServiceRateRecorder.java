package org.vvs.valimbavaka.feature.commission.service;

import java.math.BigDecimal;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

/**
 * Dated history of the salon service rates (COM-05), called by the services feature (SRV-01) when a service is created
 * or its rate changes. The services feature already depends on this one (SRV-02): the reverse, an event listened to
 * here, would close a cycle.
 */
public interface SalonServiceRateRecorder {

    /**
     * The rate applies from today's business day on, in the caller's transaction; {@code null} = the service has no
     * rate of its own from today on. Recording the rate already in force changes nothing.
     */
    void recordSalonServiceRate(UUID salonServiceId, @Nullable BigDecimal rate);
}
