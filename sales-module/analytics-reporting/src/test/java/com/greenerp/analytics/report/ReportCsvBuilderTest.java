package com.greenerp.analytics.report;

import static org.assertj.core.api.Assertions.assertThat;

import com.greenerp.analytics.snapshot.KpiValue;
import com.greenerp.analytics.snapshot.SectionStatus;
import com.greenerp.analytics.snapshot.SectionType;
import com.greenerp.analytics.snapshot.Snapshot;
import com.greenerp.analytics.snapshot.SnapshotSection;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;

class ReportCsvBuilderTest {

    private static final Instant TAKEN_AT = Instant.parse("2026-12-15T09:00:00Z");

    @Test
    void reportStatesPeriodSourcesAndMissingData() {
        Snapshot snapshot = new Snapshot();
        snapshot.setId(5L);
        snapshot.setTakenAt(TAKEN_AT);
        snapshot.setPeriodFrom(LocalDate.of(2026, 12, 1));
        snapshot.setPeriodTo(LocalDate.of(2026, 12, 15));

        KpiValue active = kpi(SectionType.STOCK, "stock.active_products", new BigDecimal("2"), "produits", null);
        KpiValue revenue = kpi(SectionType.COMMERCIAL, "sales.revenue", new BigDecimal("100.00"), "EUR", null);
        KpiValue missing = kpi(SectionType.ENVIRONMENT, "environment.emissions_kgco2e", null, "kgCO2e", "Aucun calcul");
        List<SnapshotSection> sections = List.of(
                section(SectionType.STOCK, SectionStatus.AVAILABLE, "core-management", null),
                section(SectionType.SUPPLIERS, SectionStatus.UNAVAILABLE, "procurement-management", "Connection refused"),
                section(SectionType.ENVIRONMENT, SectionStatus.AVAILABLE, "sustainability-management", null),
                section(SectionType.COMMERCIAL, SectionStatus.AVAILABLE, "core-management", null));

        String csv = ReportCsvBuilder.build(snapshot, sections, List.of(active, missing, revenue), TAKEN_AT, "tester");

        assertThat(csv).contains("Rapport GreenERP");
        assertThat(csv).contains("Période demandée;2026-12-01;2026-12-15");
        assertThat(csv).contains(";stock.active_products;;2;produits;");
        assertThat(csv).contains("SUPPLIERS;UNAVAILABLE;procurement-management").contains("Connection refused");
        assertThat(csv).contains(";environment.emissions_kgco2e;;;kgCO2e;Aucun calcul");
        assertThat(csv).contains("COMMERCIAL;AVAILABLE;core-management").contains(";sales.revenue;;100.00;EUR;");
        assertThat(csv).doesNotContain("NOT_AVAILABLE");
    }

    private static KpiValue kpi(SectionType section, String metric, BigDecimal value, String unit, String note) {
        KpiValue kpi = new KpiValue();
        kpi.setSection(section);
        kpi.setMetric(metric);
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
        section.setPeriodFrom(LocalDate.of(2026, 12, 15));
        section.setPeriodTo(LocalDate.of(2026, 12, 15));
        return section;
    }
}
