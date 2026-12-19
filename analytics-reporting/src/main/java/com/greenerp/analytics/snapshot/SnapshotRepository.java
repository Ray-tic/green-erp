package com.greenerp.analytics.snapshot;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SnapshotRepository extends JpaRepository<Snapshot, Long> {

    Optional<Snapshot> findTopByOrderByIdDesc();

    List<Snapshot> findTop20ByOrderByIdDesc();
}
