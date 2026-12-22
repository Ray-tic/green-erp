package com.greenerp.analytics.report;

import static org.assertj.core.api.Assertions.assertThat;

import com.greenerp.analytics.snapshot.KpiValue;
import com.greenerp.analytics.snapshot.SectionStatus;
import com.greenerp.analytics.snapshot.SectionType;
import com.greenerp.analytics.snapshot.Snapshot;
import com.greenerp.analytics.snapshot.SnapshotSection;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;

class ReportPdfBuilderTest {

    private static final Instant TAKEN_AT = Instant.parse("2026-12-15T10:00:00Z");

    @Test
    void pdfStatesPeriodSectionsAndNeverTurnsMissingValuesIntoZero() {
        Snapshot snapshot = new Snapshot();
        snapshot.setId(5L);
        snapshot.setTakenAt(TAKEN_AT);
        snapshot.setPeriodFrom(LocalDate.of(2026, 12, 1));
        snapshot.setPeriodTo(LocalDate.of(2026, 12, 15));
        List<SnapshotSection> sections = List.of(
                section(SectionType.COMMERCIAL, SectionStatus.AVAILABLE, "core-management", null),
                section(SectionType.SUPPLIERS, SectionStatus.UNAVAILABLE, "procurement-management", "Service indisponible"),
                section(SectionType.ENVIRONMENT, SectionStatus.AVAILABLE, "sustainability-management", null));
        List<KpiValue> kpis = List.of(
                kpi(SectionType.COMMERCIAL, "sales.revenue", "EUR", new BigDecimal("1234.5"), "EUR", null),
                kpi(SectionType.COMMERCIAL, "stock.threshold_by_product", "P-1", new BigDecimal("9"), "pcs", null),
                kpi(SectionType.ENVIRONMENT, "environment.emissions_kgco2e", null, null, "kgCO2e", "Aucun calcul"));

        byte[] pdf = ReportPdfBuilder.build(snapshot, sections, kpis, TAKEN_AT, "tester");
        String content = new String(pdf, StandardCharsets.ISO_8859_1);

        assertThat(content).startsWith("%PDF-1.4").endsWith("%%EOF\n");
        assertThat(content).contains("/Logo Do").contains("(Rapport d'activité)").contains("(Commercial)").contains("(Fournisseurs)");
        assertThat(content).contains("(Chiffre d'affaires)").contains("(1\u202f234,5)".replace('\u202f', ' '));
        assertThat(content).contains("(" + ReportPdfBuilder.MISSING + ")").contains("(Aucun calcul)");
        assertThat(content).contains("Statut : Indisponible").contains("Message : Service indisponible");
        assertThat(content).doesNotContain("threshold").doesNotContain("(0)");
    }

    private static KpiValue kpi(SectionType section, String metric, String dimension, BigDecimal value, String unit, String note) {
        KpiValue kpi = new KpiValue();
        kpi.setSection(section);
        kpi.setMetric(metric);
        kpi.setDimension(dimension);
        kpi.setNumericValue(value);
        kpi.setUnit(unit);
        kpi.setNote(note);
        return kpi;
    }

    private static SnapshotSection section(SectionType type, SectionStatus status, String source, String error) {
        SnapshotSection section = new SnapshotSection();
        section.setSection(type);
        section.setStatus(status);
        section.setSource(source);
        section.setError(error);
        section.setCollectedAt(TAKEN_AT);
        section.setPeriodFrom(LocalDate.of(2026, 12, 1));
        section.setPeriodTo(LocalDate.of(2026, 12, 15));
        return section;
    }
}
