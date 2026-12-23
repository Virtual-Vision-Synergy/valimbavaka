package org.vvs.valimbavaka.shared.excel;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class PdfColumnsTest {

    @Test
    void fitToPage_tableTooWide_shrinksOnlyTheWidestColumns() {
        // Arrange
        float[] widths = {50, 60, 200, 220};

        // Act
        PdfColumns.fitToPage(widths, 310);

        // Assert
        assertThat(widths).containsExactly(50, 60, 100, 100);
    }

    @Test
    void fitToPage_tableNarrowerThanThePage_keepsEveryWidth() {
        // Arrange
        float[] widths = {50, 60};

        // Act
        PdfColumns.fitToPage(widths, 310);

        // Assert
        assertThat(widths).containsExactly(50, 60);
    }

    @Test
    void stretchToPage_narrowTable_fillsThePageInProportion() {
        // Arrange
        float[] widths = {50, 100};

        // Act
        PdfColumns.stretchToPage(widths, 300);

        // Assert
        assertThat(widths).containsExactly(100, 200);
    }
}
