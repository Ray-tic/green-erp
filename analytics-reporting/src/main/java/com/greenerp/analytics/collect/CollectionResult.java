package com.greenerp.analytics.collect;

import com.greenerp.analytics.snapshot.SectionStatus;
import com.greenerp.analytics.snapshot.SectionType;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public record CollectionResult(
        SectionType section,
        String source,
        SectionStatus status,
        String error,
        List<KpiDraft> kpis,
        Instant collectedAt,
        LocalDate periodFrom,
        LocalDate periodTo) {

    public static CollectionResult available(
            SectionCollector collector, List<KpiDraft> kpis, LocalDate from, LocalDate to) {
        return new CollectionResult(
                collector.section(), collector.source(), SectionStatus.AVAILABLE, null, kpis, Instant.now(), from, to);
    }

    public static CollectionResult unavailable(SectionCollector collector, String error, LocalDate from, LocalDate to) {
        return new CollectionResult(
                collector.section(), collector.source(), SectionStatus.UNAVAILABLE, error, List.of(), Instant.now(), from, to);
    }
}
