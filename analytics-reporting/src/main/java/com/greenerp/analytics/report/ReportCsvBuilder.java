package com.greenerp.analytics.report;

import com.greenerp.analytics.snapshot.KpiValue;
import com.greenerp.analytics.snapshot.SectionType;
import com.greenerp.analytics.snapshot.Snapshot;
import com.greenerp.analytics.snapshot.SnapshotSection;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

public final class ReportCsvBuilder {

    private ReportCsvBuilder() {
    }

    public static String build(
            Snapshot snapshot, List<SnapshotSection> sections, List<KpiValue> kpis, Instant generatedAt, String author) {
        StringBuilder csv = new StringBuilder();
        csv.append(CsvWriter.row("Rapport GreenERP", "Synthèse stock, approvisionnement, fournisseurs et environnement"));
        csv.append(CsvWriter.row("Période demandée", snapshot.getPeriodFrom().toString(), snapshot.getPeriodTo().toString()));
        csv.append(CsvWriter.row("Généré le", generatedAt.toString(), "par", author));
        csv.append(CsvWriter.row("Instantané", String.valueOf(snapshot.getId()), "collecté le", snapshot.getTakenAt().toString()));
        csv.append(CsvWriter.row("Format", "séparateur point-virgule, décimale point, encodage UTF-8"));
        csv.append(CsvWriter.LINE_BREAK);
        csv.append(CsvWriter.row("section", "statut", "source", "collecte", "periode_debut", "periode_fin",
                "indicateur", "dimension", "valeur", "unite", "note"));

        Map<SectionType, List<KpiValue>> kpisBySection = kpis.stream().collect(Collectors.groupingBy(KpiValue::getSection));
        for (SnapshotSection section : sections) {
            List<String> prefix = List.of(
                    section.getSection().name(), section.getStatus().name(), section.getSource(),
                    section.getCollectedAt().toString(), section.getPeriodFrom().toString(), section.getPeriodTo().toString());
            List<KpiValue> sectionKpis = kpisBySection.getOrDefault(section.getSection(), List.of());
            if (sectionKpis.isEmpty()) {
                csv.append(CsvWriter.row(withTail(prefix, "", "", "", "", section.getError())));
                continue;
            }
            for (KpiValue kpi : sectionKpis) {
                csv.append(CsvWriter.row(withTail(
                        prefix, kpi.getMetric(), kpi.getDimension(),
                        kpi.getNumericValue() == null ? null : kpi.getNumericValue().toPlainString(),
                        kpi.getUnit(), kpi.getNote())));
            }
        }
        csv.append(CsvWriter.row("COMMERCIAL", "NOT_AVAILABLE", "", "", "", "", "", "", "", "",
                "Module de ventes non disponible dans cette version"));
        return csv.toString();
    }

    private static String[] withTail(List<String> prefix, String metric, String dimension, String value, String unit, String note) {
        return java.util.stream.Stream.concat(prefix.stream(), java.util.stream.Stream.of(metric, dimension, value, unit, note))
                .toArray(String[]::new);
    }
}
