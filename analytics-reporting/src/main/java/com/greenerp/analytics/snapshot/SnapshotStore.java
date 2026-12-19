package com.greenerp.analytics.snapshot;

import com.greenerp.analytics.collect.CollectionResult;
import com.greenerp.analytics.collect.KpiDraft;
import com.greenerp.analytics.common.NotFoundException;
import java.time.LocalDate;
import java.util.List;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class SnapshotStore {

    private static final int MAX_ERROR = 255;
    private static final int MAX_DIMENSION = 120;
    private static final int MAX_NOTE = 255;

    private final SnapshotRepository snapshotRepository;
    private final SnapshotSectionRepository sectionRepository;
    private final KpiValueRepository kpiRepository;

    public SnapshotStore(
            SnapshotRepository snapshotRepository,
            SnapshotSectionRepository sectionRepository,
            KpiValueRepository kpiRepository) {
        this.snapshotRepository = snapshotRepository;
        this.sectionRepository = sectionRepository;
        this.kpiRepository = kpiRepository;
    }

    @Transactional
    public SnapshotDtos.Response save(
            SnapshotTrigger trigger, LocalDate from, LocalDate to, List<CollectionResult> results) {
        Snapshot snapshot = new Snapshot();
        snapshot.setTrigger(trigger);
        snapshot.setPeriodFrom(from);
        snapshot.setPeriodTo(to);
        snapshotRepository.save(snapshot);

        for (CollectionResult result : results) {
            SnapshotSection section = new SnapshotSection();
            section.setSnapshot(snapshot);
            section.setSection(result.section());
            section.setStatus(result.status());
            section.setSource(result.source());
            section.setError(truncate(result.error(), MAX_ERROR));
            section.setCollectedAt(result.collectedAt());
            section.setPeriodFrom(result.periodFrom());
            section.setPeriodTo(result.periodTo());
            sectionRepository.save(section);
            kpiRepository.saveAll(result.kpis().stream().map(kpi -> toEntity(snapshot, result, kpi)).toList());
        }
        return toResponse(snapshot);
    }

    @Transactional(readOnly = true)
    public List<SnapshotDtos.Response> latest() {
        return snapshotRepository.findTop20ByOrderByIdDesc().stream().map(this::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public SnapshotDtos.Response find(Long id) {
        return toResponse(snapshotRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Instantané introuvable : " + id)));
    }

    private KpiValue toEntity(Snapshot snapshot, CollectionResult result, KpiDraft draft) {
        KpiValue value = new KpiValue();
        value.setSnapshot(snapshot);
        value.setSection(result.section());
        value.setMetric(draft.metric());
        value.setDimension(truncate(draft.dimension(), MAX_DIMENSION));
        value.setNumericValue(draft.value());
        value.setUnit(draft.unit());
        value.setNote(truncate(draft.note(), MAX_NOTE));
        return value;
    }

    private SnapshotDtos.Response toResponse(Snapshot snapshot) {
        List<SnapshotDtos.SectionSummary> sections = sectionRepository.findBySnapshotIdOrderByIdAsc(snapshot.getId()).stream()
                .map(section -> new SnapshotDtos.SectionSummary(
                        section.getSection(),
                        section.getStatus(),
                        section.getSource(),
                        section.getError(),
                        kpiRepository.countBySnapshotIdAndSection(snapshot.getId(), section.getSection()),
                        section.getCollectedAt(),
                        section.getPeriodFrom(),
                        section.getPeriodTo()))
                .toList();
        return new SnapshotDtos.Response(
                snapshot.getId(), snapshot.getTakenAt(), snapshot.getTrigger(), snapshot.getPeriodFrom(),
                snapshot.getPeriodTo(), sections);
    }

    private static String truncate(String value, int max) {
        return value == null || value.length() <= max ? value : value.substring(0, max);
    }
}
