package com.greenerp.core.event;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record LowStockDetected(
        UUID eventId,
        int version,
        Instant occurredAt,
        Long productId,
        String productReference,
        String productName,
        BigDecimal currentQuantity,
        BigDecimal minimumThreshold,
        String unit) {

    public static final int CURRENT_VERSION = 1;
}
