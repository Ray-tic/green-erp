package com.greenerp.analytics.dashboard;

import com.greenerp.analytics.snapshot.KpiValueRepository;
import com.greenerp.analytics.snapshot.SectionStatus;
import com.greenerp.analytics.snapshot.SectionType;
import com.greenerp.analytics.snapshot.Snapshot;
import com.greenerp.analytics.snapshot.SnapshotRepository;
import com.greenerp.analytics.snapshot.SnapshotSection;
import com.greenerp.analytics.snapshot.SnapshotSectionRepository;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

// Une section dont la source est injoignable n'est jamais remplacée par des zéros : elle est marquée
// UNAVAILABLE, et les dernières valeurs connues sont servies avec stale = true et leur date.
@Service
public class DashboardService {

    private static final String COMMERCIAL = "COMMERCIAL";

    private final SnapshotRepository snapshotRepository;
    private final SnapshotSectionRepository sectionRepository;
    private final KpiValueRepository kpiRepository;

    public DashboardService(
            SnapshotRepository snapshotRepository,
            SnapshotSectionRepository sectionRepository,
            KpiValueRepository kpiRepository) {
        this.snapshotRepository = snapshotRepository;
        this.sectionRepository = sectionRepository;
        this.kpiRepository = kpiRepository;
    }

    @Transactional(readOnly = true)
    public DashboardDtos.Dashboard build() {
        Optional<Snapshot> latest = snapshotRepository.findTopByOrderByIdDesc();
        List<DashboardDtos.SectionView> views = new ArrayList<>();
        for (SectionType type : SectionType.values()) {
            views.add(latest.map(snapshot -> view(type, snapshot)).orElseGet(() -> noData(type)));
        }
        views.add(commercial());
        return new DashboardDtos.Dashboard(Instant.now(), latest.map(Snapshot::getTakenAt).orElse(null), views);
    }

    private DashboardDtos.SectionView view(SectionType type, Snapshot snapshot) {
        Optional<SnapshotSection> current = sectionRepository.findBySnapshotIdAndSection(snapshot.getId(), type);
        if (current.isEmpty()) {
            return noData(type);
        }
        SnapshotSection section = current.get();
        if (section.getStatus() == SectionStatus.AVAILABLE) {
            return new DashboardDtos.SectionView(
                    type.name(), title(type), DashboardDtos.AVAILABLE, section.getSource(), section.getCollectedAt(),
                    section.getPeriodFrom(), section.getPeriodTo(), null, null, false, kpis(snapshot.getId(), type));
        }
        Optional<SnapshotSection> lastAvailable =
                sectionRepository.findTopBySectionAndStatusOrderByIdDesc(type, SectionStatus.AVAILABLE);
        List<DashboardDtos.KpiView> staleKpis =
                lastAvailable.map(last -> kpis(last.getSnapshot().getId(), type)).orElse(List.of());
        return new DashboardDtos.SectionView(
                type.name(), title(type), DashboardDtos.UNAVAILABLE, section.getSource(), section.getCollectedAt(),
                section.getPeriodFrom(), section.getPeriodTo(), section.getError(),
                lastAvailable.map(SnapshotSection::getCollectedAt).orElse(null), lastAvailable.isPresent(), staleKpis);
    }

    private List<DashboardDtos.KpiView> kpis(Long snapshotId, SectionType type) {
        return kpiRepository.findBySnapshotIdAndSectionOrderByMetricAscDimensionAsc(snapshotId, type).stream()
                .map(kpi -> new DashboardDtos.KpiView(
                        kpi.getMetric(), kpi.getDimension(), kpi.getNumericValue(), kpi.getUnit(), kpi.getNote()))
                .toList();
    }

    private DashboardDtos.SectionView noData(SectionType type) {
        return new DashboardDtos.SectionView(
                type.name(), title(type), DashboardDtos.NO_DATA, null, null, null, null,
                "Aucun instantané : lancez POST /snapshots/refresh", null, false, List.of());
    }

    private DashboardDtos.SectionView commercial() {
        return new DashboardDtos.SectionView(
                COMMERCIAL, "Commercial", DashboardDtos.NOT_AVAILABLE, null, null, null, null,
                "Module de ventes non disponible dans cette version : aucun indicateur n'est affiché", null, false, List.of());
    }

    private static String title(SectionType type) {
        return switch (type) {
            case STOCK -> "Stock";
            case PROCUREMENT -> "Approvisionnement";
            case SUPPLIERS -> "Fournisseurs";
            case ENVIRONMENT -> "Environnement";
        };
    }
}
