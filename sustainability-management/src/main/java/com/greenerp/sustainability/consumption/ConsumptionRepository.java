package com.greenerp.sustainability.consumption;

import java.time.LocalDate;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface ConsumptionRepository extends JpaRepository<Consumption, Long>, JpaSpecificationExecutor<Consumption> {

    List<Consumption> findByPeriodStartBetween(LocalDate from, LocalDate to);
}
