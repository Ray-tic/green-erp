package com.greenerp.core.event;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

// Le Core n'exploite pas les champs environnementaux (version 2) : ils sont déclarés pour que la
// désérialisation ne dépende pas du traitement des propriétés inconnues.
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
