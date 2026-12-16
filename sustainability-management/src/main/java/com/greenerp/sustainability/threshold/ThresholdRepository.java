package com.greenerp.sustainability.threshold;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ThresholdRepository extends JpaRepository<Threshold, Long> {

    List<Threshold> findByActiveTrue();

    List<Threshold> findAllByOrderByIdDesc();
}
