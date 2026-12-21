package com.greenerp.analytics.report;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class PdfDocumentTest {

    private static final float[] COLUMNS = {200, 100, 215};
    private static final String[] HEADERS = {"Indicateur", "Valeur", "Note"};

    @Test
    void sanitizeReplacesCharactersOutsideTheWinAnsiSet() {
        assertThat(PdfDocument.sanitize("CO₂e ≥ 3 → éà « » 日本")).isEqualTo("CO2e >= 3 -> éà « » ??");
    }

    @Test
    void wrapNeverExceedsTheColumnAndKeepsEveryWord() {
        List<String> lines = PdfDocument.wrap("Un texte assez long pour être découpé en plusieurs lignes dans une colonne étroite", 80, 9);

        assertThat(lines).hasSizeGreaterThan(2);
        assertThat(lines).allSatisfy(line -> assertThat(line.length()).isLessThanOrEqualTo(16));
        assertThat(String.join(" ", lines)).isEqualTo("Un texte assez long pour être découpé en plusieurs lignes dans une colonne étroite");
    }

    @Test
    void wrapCutsAWordLongerThanTheColumn() {
        List<String> lines = PdfDocument.wrap("ABCDEFGHIJKLMNOPQRSTUVWXYZABCDEFGHIJKLMNOPQRSTUVWXYZ", 60, 9);

        assertThat(lines).hasSizeGreaterThan(1);
        assertThat(String.join("", lines)).isEqualTo("ABCDEFGHIJKLMNOPQRSTUVWXYZABCDEFGHIJKLMNOPQRSTUVWXYZ");
    }

    @Test
    void documentIsStructurallyAPdfAndPaginatesLongTables() {
        PdfDocument pdf = new PdfDocument("Pied de page");
        pdf.title("Titre");
        List<String[]> rows = new ArrayList<>();
        for (int index = 0; index < 120; index++) {
            rows.add(new String[] {"Indicateur " + index, String.valueOf(index), "note"});
        }
        pdf.table(COLUMNS, HEADERS, rows);

        String content = new String(pdf.toBytes(), StandardCharsets.ISO_8859_1);

        assertThat(content).startsWith("%PDF-1.4").endsWith("%%EOF\n");
        int pages = content.split("/Type /Page ", -1).length - 1;
        assertThat(pages).isGreaterThan(2);
        assertThat(content).contains("/Count " + pages).contains("Page 1 / " + pages).contains("Page " + pages + " / " + pages);
        assertThat(content.split("\\(Indicateur\\) Tj", -1).length - 1).isEqualTo(pages);
    }

    @Test
    void parenthesesAndBackslashesAreEscapedInTextStrings() {
        PdfDocument pdf = new PdfDocument("Pied");
        pdf.paragraph("valeur (estimée) a\\b");

        String content = new String(pdf.toBytes(), StandardCharsets.ISO_8859_1);

        assertThat(content).contains("(valeur \\(estim\u00e9e\\) a\\\\b) Tj");
    }
}
