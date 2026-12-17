package com.greenerp.procurement.order;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ReceptionRepository extends JpaRepository<Reception, Long> {

    Optional<Reception> findByPurchaseOrderIdAndClientReference(Long purchaseOrderId, String clientReference);

    List<Reception> findByPurchaseOrderIdOrderByIdAsc(Long purchaseOrderId);

    List<Reception> findTop50ByEventPublishedAtIsNullOrderByIdAsc();
}
