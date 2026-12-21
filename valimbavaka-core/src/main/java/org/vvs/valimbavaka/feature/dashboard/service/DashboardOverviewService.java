package org.vvs.valimbavaka.feature.dashboard.service;

import org.vvs.valimbavaka.feature.dashboard.dto.DashboardOverviewRDto;

/** Frame of the cockpit (DSH-01), read apart from the indicators so that a failure of one leaves the other. */
public interface DashboardOverviewService {

    /** State of today, turnover and target of the current month, best articles and sellers of the month. */
    DashboardOverviewRDto getOverview();
}
