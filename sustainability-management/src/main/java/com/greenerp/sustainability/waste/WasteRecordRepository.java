package com.greenerp.sustainability.waste;

import java.time.LocalDate;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface WasteRecordRepository extends JpaRepository<WasteRecord, Long>, JpaSpecificationExecutor<WasteRecord> {

    List<WasteRecord> findByPeriodStartBetween(LocalDate from, LocalDate to);
}
