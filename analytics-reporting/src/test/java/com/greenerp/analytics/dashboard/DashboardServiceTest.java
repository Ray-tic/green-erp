package com.greenerp.analytics.dashboard;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;

import com.greenerp.analytics.snapshot.KpiValue;
import com.greenerp.analytics.snapshot.KpiValueRepository;
import com.greenerp.analytics.snapshot.SectionStatus;
import com.greenerp.analytics.snapshot.SectionType;
import com.greenerp.analytics.snapshot.Snapshot;
import com.greenerp.analytics.snapshot.SnapshotRepository;
import com.greenerp.analytics.snapshot.SnapshotSection;
import com.greenerp.analytics.snapshot.SnapshotSectionRepository;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class DashboardServiceTest {

    private static final Instant EARLIER = Instant.parse("2026-12-15T08:00:00Z");
    private static final Instant LATER = Instant.parse("2026-12-15T09:00:00Z");

    @Mock
    private SnapshotRepository snapshotRepository;
    @Mock
    private SnapshotSectionRepository sectionRepository;
    @Mock
    private KpiValueRepository kpiRepository;

    @InjectMocks
    private DashboardService service;

    @Test
    void unavailableSectionServesStaleValuesInsteadOfZeros() {
        Snapshot first = snapshot(1L, EARLIER);
        Snapshot second = snapshot(2L, LATER);
        lenient().when(snapshotRepository.findTopByOrderByIdDesc()).thenReturn(Optional.of(second));
        lenient().when(sectionRepository.findBySnapshotIdAndSection(2L, SectionType.STOCK))
                .thenReturn(Optional.of(section(second, SectionStatus.UNAVAILABLE, LATER, "Service indisponible")));
        lenient().when(sectionRepository.findTopBySectionAndStatusOrderByIdDesc(SectionType.STOCK, SectionStatus.AVAILABLE))
                .thenReturn(Optional.of(section(first, SectionStatus.AVAILABLE, EARLIER, null)));
        lenient().when(kpiRepository.findBySnapshotIdAndSectionOrderByMetricAscDimensionAsc(1L, SectionType.STOCK))
                .thenReturn(List.of(kpi("stock.active_products", "3")));

        DashboardDtos.Dashboard dashboard = service.build();

        DashboardDtos.SectionView stock = view(dashboard, "STOCK");
        assertThat(stock.status()).isEqualTo(DashboardDtos.UNAVAILABLE);
        assertThat(stock.stale()).isTrue();
        assertThat(stock.message()).contains("indisponible");
        assertThat(stock.lastAvailableAt()).isEqualTo(EARLIER);
        assertThat(stock.kpis()).hasSize(1);
        assertThat(stock.kpis().get(0).value()).isEqualByComparingTo("3");
    }

    @Test
    void sectionsMissingFromTheSnapshotHaveNoData() {
        lenient().when(snapshotRepository.findTopByOrderByIdDesc()).thenReturn(Optional.of(snapshot(2L, LATER)));
        lenient().when(sectionRepository.findBySnapshotIdAndSection(any(Long.class), any(SectionType.class)))
                .thenReturn(Optional.empty());

        DashboardDtos.Dashboard dashboard = service.build();

        assertThat(view(dashboard, "PROCUREMENT").status()).isEqualTo(DashboardDtos.NO_DATA);
        assertThat(view(dashboard, "PROCUREMENT").kpis()).isEmpty();
    }

    @Test
    void commercialSectionHasNoDataBeforeTheFirstSnapshotInsteadOfZeros() {
        lenient().when(snapshotRepository.findTopByOrderByIdDesc()).thenReturn(Optional.empty());

        DashboardDtos.Dashboard dashboard = service.build();

        DashboardDtos.SectionView commercial = view(dashboard, "COMMERCIAL");
        assertThat(commercial.status()).isEqualTo(DashboardDtos.NO_DATA);
        assertThat(commercial.kpis()).isEmpty();
        assertThat(dashboard.snapshotTakenAt()).isNull();
        assertThat(view(dashboard, "STOCK").status()).isEqualTo(DashboardDtos.NO_DATA);
    }

    @Test
    void commercialSectionServesTheCollectedIndicators() {
        Snapshot snapshot = snapshot(3L, LATER);
        SnapshotSection commercial = section(snapshot, SectionStatus.AVAILABLE, LATER, null);
        commercial.setSection(SectionType.COMMERCIAL);
        lenient().when(snapshotRepository.findTopByOrderByIdDesc()).thenReturn(Optional.of(snapshot));
        lenient().when(sectionRepository.findBySnapshotIdAndSection(3L, SectionType.COMMERCIAL))
                .thenReturn(Optional.of(commercial));
        lenient().when(kpiRepository.findBySnapshotIdAndSectionOrderByMetricAscDimensionAsc(3L, SectionType.COMMERCIAL))
                .thenReturn(List.of(kpi("sales.delivered_orders", "4")));

        DashboardDtos.SectionView view = view(service.build(), "COMMERCIAL");

        assertThat(view.status()).isEqualTo(DashboardDtos.AVAILABLE);
        assertThat(view.title()).isEqualTo("Commercial");
        assertThat(view.kpis()).hasSize(1);
        assertThat(view.kpis().get(0).value()).isEqualByComparingTo("4");
    }

    private static DashboardDtos.SectionView view(DashboardDtos.Dashboard dashboard, String section) {
        return dashboard.sections().stream().filter(view -> view.section().equals(section)).findFirst().orElseThrow();
    }

    private static Snapshot snapshot(Long id, Instant takenAt) {
        Snapshot snapshot = new Snapshot();
        snapshot.setId(id);
        snapshot.setTakenAt(takenAt);
        return snapshot;
    }

    private static SnapshotSection section(Snapshot snapshot, SectionStatus status, Instant collectedAt, String error) {
        SnapshotSection section = new SnapshotSection();
        section.setSnapshot(snapshot);
        section.setSection(SectionType.STOCK);
        section.setStatus(status);
        section.setSource("core-management");
        section.setError(error);
        section.setCollectedAt(collectedAt);
        section.setPeriodFrom(LocalDate.of(2026, 12, 15));
        section.setPeriodTo(LocalDate.of(2026, 12, 15));
        return section;
    }

    private static KpiValue kpi(String metric, String value) {
        KpiValue kpi = new KpiValue();
        kpi.setMetric(metric);
        kpi.setNumericValue(new BigDecimal(value));
        kpi.setUnit("produits");
        return kpi;
    }
}
