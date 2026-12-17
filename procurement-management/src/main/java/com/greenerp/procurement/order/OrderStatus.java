package com.greenerp.procurement.order;

public enum OrderStatus {
    CREATED,
    SENT,
    PARTIALLY_RECEIVED,
    RECEIVED,
    CANCELLED;

    public boolean canTransitionTo(OrderStatus next) {
        return switch (this) {
            case CREATED -> next == SENT || next == CANCELLED;
            case SENT -> next == PARTIALLY_RECEIVED || next == RECEIVED || next == CANCELLED;
            case PARTIALLY_RECEIVED -> next == PARTIALLY_RECEIVED || next == RECEIVED;
            case RECEIVED, CANCELLED -> false;
        };
    }

    public boolean acceptsReceptions() {
        return this == SENT || this == PARTIALLY_RECEIVED;
    }
}
