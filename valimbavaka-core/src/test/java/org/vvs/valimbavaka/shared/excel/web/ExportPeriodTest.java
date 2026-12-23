package org.vvs.valimbavaka.shared.excel.web;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class ExportPeriodTest {

    @Test
    void describe_periodDayOrMonth_isWrittenInFrench() {
        assertThat(ExportPeriod.describe("2026-12-01", "2026-12-23", null))
                .containsExactly("Période : du 01/12/2026 au 23/12/2026");
        assertThat(ExportPeriod.describe("2026-12-23", "2026-12-23", null)).containsExactly("Période : 23/12/2026");
        assertThat(ExportPeriod.describe(null, null, "2026-12")).containsExactly("Mois : 12/2026");
    }

    @Test
    void describe_missingOrUnreadablePeriod_isLeftOut() {
        assertThat(ExportPeriod.describe(null, null, null)).isEmpty();
        assertThat(ExportPeriod.describe("2026-12-01", "", null)).isEmpty();
        assertThat(ExportPeriod.describe("hier", "demain", null)).isEmpty();
    }
}
