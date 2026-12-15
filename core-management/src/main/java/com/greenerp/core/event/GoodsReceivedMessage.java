package com.greenerp.core.event;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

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
        String unit) {
}
