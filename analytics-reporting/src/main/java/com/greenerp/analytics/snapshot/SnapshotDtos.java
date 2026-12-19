package com.greenerp.analytics.snapshot;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public final class SnapshotDtos {

    private SnapshotDtos() {
    }

    public record SectionSummary(
            SectionType section,
            SectionStatus status,
            String source,
            String error,
            long kpiCount,
            Instant collectedAt,
            LocalDate periodFrom,
            LocalDate periodTo) {
    }

    public record Response(
            Long id,
            Instant takenAt,
            SnapshotTrigger trigger,
            LocalDate periodFrom,
            LocalDate periodTo,
            List<SectionSummary> sections) {
    }
}
