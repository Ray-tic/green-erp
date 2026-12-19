package com.greenerp.analytics.snapshot;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import com.greenerp.analytics.collect.CollectionResult;
import com.greenerp.analytics.collect.KpiDraft;
import com.greenerp.analytics.collect.SectionCollector;
import com.greenerp.analytics.common.BusinessRuleException;
import com.greenerp.analytics.source.SourceUnavailableException;
import java.time.LocalDate;
import java.util.List;
import java.util.function.Supplier;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class SnapshotServiceTest {

    private static final LocalDate FROM = LocalDate.of(2026, 12, 1);
    private static final LocalDate TO = LocalDate.of(2026, 12, 15);

    @Mock
    private SnapshotStore store;

    @Captor
    private ArgumentCaptor<List<CollectionResult>> resultsCaptor;

    @Test
    void unavailableSourceDoesNotStopTheOtherSections() {
        SectionCollector failing = collector(SectionType.STOCK, true, () -> {
            throw new SourceUnavailableException("core-management", new RuntimeException("Connection refused"));
        });
        SectionCollector working = collector(
                SectionType.ENVIRONMENT, false, () -> List.of(KpiDraft.count("environment.open_alerts", null, 2, "alertes")));

        new SnapshotService(List.of(failing, working), store).refresh(SnapshotTrigger.MANUAL, FROM, TO);

        verify(store).save(eq(SnapshotTrigger.MANUAL), eq(FROM), eq(TO), resultsCaptor.capture());
        CollectionResult stock = resultsCaptor.getValue().get(0);
        CollectionResult environment = resultsCaptor.getValue().get(1);
        assertThat(stock.status()).isEqualTo(SectionStatus.UNAVAILABLE);
        assertThat(stock.error()).contains("indisponible").contains("Connection refused");
        assertThat(stock.kpis()).isEmpty();
        assertThat(stock.periodFrom()).isEqualTo(LocalDate.now());
        assertThat(environment.status()).isEqualTo(SectionStatus.AVAILABLE);
        assertThat(environment.kpis()).hasSize(1);
        assertThat(environment.periodFrom()).isEqualTo(FROM);
        assertThat(environment.periodTo()).isEqualTo(TO);
    }

    @Test
    void unexpectedResponseMarksTheSectionUnavailable() {
        SectionCollector broken = collector(SectionType.STOCK, true, () -> {
            throw new IllegalStateException("format inattendu");
        });

        new SnapshotService(List.of(broken), store).refresh(SnapshotTrigger.SCHEDULED, FROM, TO);

        verify(store).save(eq(SnapshotTrigger.SCHEDULED), eq(FROM), eq(TO), resultsCaptor.capture());
        assertThat(resultsCaptor.getValue().get(0).status()).isEqualTo(SectionStatus.UNAVAILABLE);
        assertThat(resultsCaptor.getValue().get(0).error()).contains("Réponse inattendue");
    }

    @Test
    void endBeforeStartIsRejected() {
        assertThatThrownBy(() -> new SnapshotService(List.of(), store).refresh(SnapshotTrigger.MANUAL, TO, FROM))
                .isInstanceOf(BusinessRuleException.class);
        verifyNoInteractions(store);
    }

    private static SectionCollector collector(SectionType section, boolean pointInTime, Supplier<List<KpiDraft>> behaviour) {
        return new SectionCollector() {
            @Override
            public SectionType section() {
                return section;
            }

            @Override
            public String source() {
                return "source-" + section;
            }

            @Override
            public List<KpiDraft> collect(LocalDate from, LocalDate to) {
                return behaviour.get();
            }

            @Override
            public boolean pointInTime() {
                return pointInTime;
            }
        };
    }
}
