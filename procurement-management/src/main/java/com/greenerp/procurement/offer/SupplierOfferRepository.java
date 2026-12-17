package com.greenerp.procurement.offer;

import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SupplierOfferRepository extends JpaRepository<SupplierOffer, Long> {

    List<SupplierOffer> findByPurchaseRequestIdOrderByIdAsc(Long purchaseRequestId);

    boolean existsByPurchaseRequestIdAndSupplierId(Long purchaseRequestId, Long supplierId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select o from SupplierOffer o where o.id = :id")
    Optional<SupplierOffer> findByIdForUpdate(@Param("id") Long id);
}
