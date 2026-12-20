package com.greenerp.procurement.evaluation;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SupplierRatingRepository extends JpaRepository<SupplierRating, Long> {

    List<SupplierRating> findBySupplierIdOrderByIdDesc(Long supplierId);

    boolean existsByPurchaseOrderId(Long purchaseOrderId);
}
