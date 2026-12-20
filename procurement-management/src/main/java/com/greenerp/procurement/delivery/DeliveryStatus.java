package com.greenerp.procurement.delivery;

import java.util.List;

public enum DeliveryStatus {
    PLANNED,
    IN_TRANSIT,
    DELIVERED,
    CANCELLED;

    public static final List<DeliveryStatus> ACTIVE = List.of(PLANNED, IN_TRANSIT);

    public boolean isActive() {
        return ACTIVE.contains(this);
    }

    public boolean canTransitionTo(DeliveryStatus next) {
        return switch (this) {
            case PLANNED -> next == IN_TRANSIT || next == DELIVERED || next == CANCELLED;
            case IN_TRANSIT -> next == DELIVERED || next == CANCELLED;
            case DELIVERED, CANCELLED -> false;
        };
    }
}
