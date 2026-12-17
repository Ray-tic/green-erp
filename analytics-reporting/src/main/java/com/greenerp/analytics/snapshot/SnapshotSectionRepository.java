package com.greenerp.analytics.snapshot;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SnapshotSectionRepository extends JpaRepository<SnapshotSection, Long> {

    List<SnapshotSection> findBySnapshotIdOrderByIdAsc(Long snapshotId);

    Optional<SnapshotSection> findBySnapshotIdAndSection(Long snapshotId, SectionType section);

    Optional<SnapshotSection> findTopBySectionAndStatusOrderByIdDesc(SectionType section, SectionStatus status);
}
