package com.greenerp.sustainability.purchase;

import java.time.LocalDate;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface PurchaseEmissionRepository
        extends JpaRepository<PurchaseEmission, Long>, JpaSpecificationExecutor<PurchaseEmission> {

    boolean existsByReceptionId(Long receptionId);

    List<PurchaseEmission> findByReceivedOnBetween(LocalDate from, LocalDate to);
}
