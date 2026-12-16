package com.greenerp.sustainability.purchase;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

// Les champs à partir de supplierName n'existent qu'en version 2 : ils valent null dans un message de version 1.
public record GoodsReceivedMessage(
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
}
