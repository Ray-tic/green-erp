package com.greenerp.analytics.snapshot;

import java.time.Instant;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface KpiValueRepository extends JpaRepository<KpiValue, Long> {

    List<KpiValue> findBySnapshotIdAndSectionOrderByMetricAscDimensionAsc(Long snapshotId, SectionType section);

    List<KpiValue> findBySnapshotIdOrderBySectionAscMetricAscDimensionAsc(Long snapshotId);

    long countBySnapshotIdAndSection(Long snapshotId, SectionType section);

    @Query("""
            select k from KpiValue k join fetch k.snapshot s
            where k.metric = :metric and k.dimension = :dimension and s.takenAt >= :from and s.takenAt < :to
            order by s.takenAt
            """)
    List<KpiValue> historyForDimension(
            @Param("metric") String metric,
            @Param("dimension") String dimension,
            @Param("from") Instant from,
            @Param("to") Instant to);

    @Query("""
            select k from KpiValue k join fetch k.snapshot s
            where k.metric = :metric and s.takenAt >= :from and s.takenAt < :to
            order by s.takenAt, k.dimension
            """)
    List<KpiValue> historyAllDimensions(
            @Param("metric") String metric, @Param("from") Instant from, @Param("to") Instant to);
}
