package com.greenerp.analytics.report;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class CsvWriterTest {

    @Test
    void plainValuesAreLeftUntouched() {
        assertThat(CsvWriter.escape("kg")).isEqualTo("kg");
        assertThat(CsvWriter.escape("12.5")).isEqualTo("12.5");
    }

    @Test
    void nullBecomesAnEmptyCell() {
        assertThat(CsvWriter.escape(null)).isEmpty();
    }

    @Test
    void separatorsAndQuotesAreEscaped() {
        assertThat(CsvWriter.escape("a;b")).isEqualTo("\"a;b\"");
        assertThat(CsvWriter.escape("dit \"oui\"")).isEqualTo("\"dit \"\"oui\"\"\"");
    }

    @Test
    void spreadsheetFormulasAreNeutralized() {
        assertThat(CsvWriter.escape("=SUM(A1:A9)")).isEqualTo("'=SUM(A1:A9)");
        assertThat(CsvWriter.escape("@cmd")).isEqualTo("'@cmd");
        assertThat(CsvWriter.escape("-texte")).isEqualTo("'-texte");
    }

    @Test
    void negativeNumbersAreKept() {
        assertThat(CsvWriter.escape("-12.5")).isEqualTo("-12.5");
    }

    @Test
    void rowJoinsFieldsWithSemicolons() {
        assertThat(CsvWriter.row("a", null, "b")).isEqualTo("a;;b\r\n");
    }
}
