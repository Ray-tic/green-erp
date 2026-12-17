package com.greenerp.sustainability.waste;

import java.time.LocalDate;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface RecyclingRecordRepository
        extends JpaRepository<RecyclingRecord, Long>, JpaSpecificationExecutor<RecyclingRecord> {

    List<RecyclingRecord> findByPeriodStartBetween(LocalDate from, LocalDate to);
}
