package com.greenerp.sustainability.threshold;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AlertRepository extends JpaRepository<Alert, Long> {

    Optional<Alert> findByThresholdIdAndPeriodMonth(Long thresholdId, LocalDate periodMonth);

    List<Alert> findAllByOrderByIdDesc();

    List<Alert> findByStatusOrderByIdDesc(AlertStatus status);
}
