package com.greenerp.analytics.snapshot;

import static org.assertj.core.api.Assertions.assertThat;

import com.greenerp.analytics.AbstractIntegrationTest;
import java.time.Instant;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.annotation.Transactional;

@Transactional
class CommercialSectionIntegrationTest extends AbstractIntegrationTest {

    @Autowired
    private SnapshotRepository snapshotRepository;
    @Autowired
    private SnapshotSectionRepository sectionRepository;

    @Test
    void everySectionTypeIsAcceptedByTheDatabaseConstraint() {
        Snapshot snapshot = new Snapshot();
        snapshot.setTakenAt(Instant.now());
        snapshot.setTrigger(SnapshotTrigger.MANUAL);
        snapshot.setPeriodFrom(LocalDate.of(2026, 12, 1));
        snapshot.setPeriodTo(LocalDate.of(2026, 12, 20));
        snapshotRepository.save(snapshot);

        for (SectionType type : SectionType.values()) {
            SnapshotSection section = new SnapshotSection();
            section.setSnapshot(snapshot);
            section.setSection(type);
            section.setStatus(SectionStatus.AVAILABLE);
            section.setSource("test");
            section.setCollectedAt(Instant.now());
            section.setPeriodFrom(snapshot.getPeriodFrom());
            section.setPeriodTo(snapshot.getPeriodTo());
            sectionRepository.saveAndFlush(section);
        }

        assertThat(sectionRepository.findBySnapshotIdOrderByIdAsc(snapshot.getId())).hasSize(SectionType.values().length);
        assertThat(sectionRepository.findBySnapshotIdAndSection(snapshot.getId(), SectionType.COMMERCIAL)).isPresent();
    }
}
