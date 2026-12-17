package com.greenerp.analytics.dashboard;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public final class DashboardDtos {

    public static final String AVAILABLE = "AVAILABLE";
    public static final String UNAVAILABLE = "UNAVAILABLE";
    public static final String NO_DATA = "NO_DATA";
    public static final String NOT_AVAILABLE = "NOT_AVAILABLE";

    private DashboardDtos() {
    }

    public record KpiView(String metric, String dimension, BigDecimal value, String unit, String note) {
    }

    public record SectionView(
            String section,
            String title,
            String status,
            String source,
            Instant collectedAt,
            LocalDate periodFrom,
            LocalDate periodTo,
            String message,
            Instant lastAvailableAt,
            boolean stale,
            List<KpiView> kpis) {
    }

    public record Dashboard(Instant generatedAt, Instant snapshotTakenAt, List<SectionView> sections) {
    }

    public record HistoryPoint(Instant takenAt, String dimension, BigDecimal value, String unit, String note) {
    }
}
