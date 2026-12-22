package com.greenerp.analytics.report;

import com.greenerp.analytics.snapshot.KpiValue;
import com.greenerp.analytics.snapshot.SectionType;
import com.greenerp.analytics.snapshot.Snapshot;
import com.greenerp.analytics.snapshot.SnapshotSection;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.text.NumberFormat;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

public final class ReportPdfBuilder {

    static final String MISSING = "Non disponible";

    private static final float[] COLUMN_WIDTHS = {130, 100, 85, 45, 155};
    private static final String[] HEADERS = {"Indicateur", "Détail", "Valeur", "Unité", "Note"};
    private static final Set<String> HIDDEN_METRICS = Set.of("stock.threshold_by_product");
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    private static final int LOGO_PIXEL_WIDTH = 520;
    private static final int LOGO_PIXEL_HEIGHT = 439;
    private static final float LOGO_HEIGHT = 80;

    private ReportPdfBuilder() {
    }

    private static byte[] logo() {
        try (InputStream stream = ReportPdfBuilder.class.getResourceAsStream("/report-logo.jpg")) {
            return Objects.requireNonNull(stream, "report-logo.jpg").readAllBytes();
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }

    public static byte[] build(
            Snapshot snapshot, List<SnapshotSection> sections, List<KpiValue> kpis, Instant generatedAt, String author) {
        PdfDocument pdf = new PdfDocument(
                "Rapport du " + snapshot.getPeriodFrom() + " au " + snapshot.getPeriodTo());
        pdf.image(logo(), LOGO_PIXEL_WIDTH, LOGO_PIXEL_HEIGHT, LOGO_HEIGHT);
        pdf.title("Rapport d'activité");
        pdf.paragraph("Période demandée : du " + date(snapshot.getPeriodFrom()) + " au " + date(snapshot.getPeriodTo()));
        pdf.paragraph("Généré le " + dateTime(generatedAt) + " par " + author + " - Instantané n° " + snapshot.getId()
                + " collecté le " + dateTime(snapshot.getTakenAt()));
        pdf.paragraph("« " + MISSING + " » signale une valeur absente ou impossible à calculer : elle n'est jamais "
                + "remplacée par un zéro. Les émissions de CO2e sont des estimations lorsque les données ne sont pas vérifiées.");

        Map<SectionType, List<KpiValue>> kpisBySection = kpis.stream().collect(Collectors.groupingBy(KpiValue::getSection));
        NumberFormat numbers = NumberFormat.getNumberInstance(Locale.FRANCE);
        numbers.setMaximumFractionDigits(3);
        for (SnapshotSection section : sections) {
            pdf.heading(MetricLabels.section(section.getSection()));
            pdf.paragraph("Statut : " + MetricLabels.status(section.getStatus()) + " - Source : " + section.getSource()
                    + " - Période : du " + date(section.getPeriodFrom()) + " au " + date(section.getPeriodTo())
                    + " - Collecté le " + dateTime(section.getCollectedAt()));
            if (section.getError() != null && !section.getError().isBlank()) {
                pdf.paragraph("Message : " + section.getError());
            }
            List<String[]> rows = new ArrayList<>();
            for (KpiValue kpi : kpisBySection.getOrDefault(section.getSection(), List.of())) {
                if (!HIDDEN_METRICS.contains(kpi.getMetric())) {
                    rows.add(row(kpi, numbers));
                }
            }
            if (rows.isEmpty()) {
                pdf.paragraph("Aucun indicateur.");
            } else {
                pdf.table(COLUMN_WIDTHS, HEADERS, rows);
            }
        }
        return pdf.toBytes();
    }

    private static String[] row(KpiValue kpi, NumberFormat numbers) {
        return new String[] {
            MetricLabels.metric(kpi.getMetric()),
            kpi.getDimension() == null ? "" : kpi.getDimension(),
            kpi.getNumericValue() == null ? MISSING : numbers.format(kpi.getNumericValue()),
            kpi.getUnit() == null ? "" : kpi.getUnit(),
            kpi.getNote() == null ? "" : kpi.getNote()
        };
    }

    private static String date(LocalDate date) {
        return date == null ? "-" : DATE.format(date);
    }

    private static String dateTime(Instant instant) {
        return instant == null ? "-" : DATE_TIME.format(instant.atZone(ZoneOffset.UTC)) + " UTC";
    }
}
