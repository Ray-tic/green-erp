package com.greenerp.procurement.event;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

// Version 2 : ajout du fournisseur et des données environnementales de l'offre retenue
// (les champs sont nuls quand le fournisseur n'a rien déclaré).
public record GoodsReceived(
        UUID eventId,
        int version,
        Instant occurredAt,
        Long receptionId,
        Long purchaseOrderId,
        Long productId,
        String productReference,
        Long warehouseId,
        BigDecimal quantity,
        String unit,
        String supplierName,
        String originCountry,
        String transportMode,
        BigDecimal co2ePerUnitKg,
        String dataQuality) {

    public static final int CURRENT_VERSION = 2;
}
