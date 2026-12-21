package org.vvs.valimbavaka.shared.excel;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class PdfTableWriterTest {

    @Test
    void fitToPage_tableTooWide_shrinksOnlyTheWidestColumns() {
        // Arrange
        float[] widths = {50, 60, 200, 220};

        // Act
        PdfTableWriter.fitToPage(widths, 310);

        // Assert
        assertThat(widths).containsExactly(50, 60, 100, 100);
    }

    @Test
    void fitToPage_tableNarrowerThanThePage_keepsEveryWidth() {
        // Arrange
        float[] widths = {50, 60};

        // Act
        PdfTableWriter.fitToPage(widths, 310);

        // Assert
        assertThat(widths).containsExactly(50, 60);
    }
}
