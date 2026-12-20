package com.greenerp.procurement.order;

import jakarta.persistence.LockModeType;
import java.math.BigDecimal;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PurchaseOrderRepository extends JpaRepository<PurchaseOrder, Long> {

    List<PurchaseOrder> findAllByOrderByIdDesc();

    List<PurchaseOrder> findBySupplierIdOrderByIdDesc(Long supplierId);

    List<PurchaseOrder> findByProductIdAndReceivedQuantityGreaterThanOrderByIdDesc(Long productId, BigDecimal quantity);

    boolean existsBySupplierIdAndStatusIn(Long supplierId, Collection<OrderStatus> statuses);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select o from PurchaseOrder o where o.id = :id")
    Optional<PurchaseOrder> findByIdForUpdate(@Param("id") Long id);
}
