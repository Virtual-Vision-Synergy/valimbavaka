package org.vvs.valimbavaka.feature.salonservice.domain;

/** Status of a performed service: recorded once, then possibly cancelled by the administrator (SRV-05). */
public enum ServiceRecordStatus {
    VALIDATED,
    CANCELLED
}
