package com.greenerp.procurement.delivery;

import jakarta.persistence.LockModeType;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface DeliveryRepository extends JpaRepository<Delivery, Long> {

    List<Delivery> findAllByOrderByIdDesc();

    List<Delivery> findByStatusOrderByIdDesc(DeliveryStatus status);

    List<Delivery> findByPurchaseOrderIdOrderByIdAsc(Long purchaseOrderId);

    List<Delivery> findByPurchaseOrderIdAndStatusIn(Long purchaseOrderId, Collection<DeliveryStatus> statuses);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select d from Delivery d where d.id = :id")
    Optional<Delivery> findByIdForUpdate(@Param("id") Long id);
}
