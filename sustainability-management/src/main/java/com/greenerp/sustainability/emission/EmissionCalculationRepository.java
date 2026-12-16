package com.greenerp.sustainability.emission;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EmissionCalculationRepository extends JpaRepository<EmissionCalculation, Long> {

    Optional<EmissionCalculation> findBySourceTypeAndSourceIdAndSupersededAtIsNull(
            EmissionSourceType sourceType, Long sourceId);

    List<EmissionCalculation> findBySourceTypeAndSourceIdInAndSupersededAtIsNull(
            EmissionSourceType sourceType, Collection<Long> sourceIds);

    List<EmissionCalculation> findBySourceTypeAndSourceIdOrderByIdDesc(EmissionSourceType sourceType, Long sourceId);
}
