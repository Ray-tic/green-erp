package com.greenerp.procurement.event;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record LowStockDetectedMessage(
        UUID eventId,
        int version,
        Instant occurredAt,
        Long productId,
        String productReference,
        String productName,
        BigDecimal currentQuantity,
        BigDecimal minimumThreshold,
        String unit) {
}
