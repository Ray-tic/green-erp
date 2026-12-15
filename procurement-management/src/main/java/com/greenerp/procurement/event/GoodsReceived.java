package com.greenerp.procurement.event;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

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
        String unit) {

    public static final int CURRENT_VERSION = 1;
}
