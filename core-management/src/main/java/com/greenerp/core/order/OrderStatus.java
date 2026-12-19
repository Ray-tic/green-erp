package com.greenerp.core.order;

import java.util.List;

public enum OrderStatus {
    DRAFT("brouillon"),
    CONFIRMED("confirmée"),
    DELIVERED("livrée"),
    CANCELLED("annulée");

    public static final List<OrderStatus> OPEN = List.of(DRAFT, CONFIRMED);

    private final String label;

    OrderStatus(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }

    public boolean canTransitionTo(OrderStatus next) {
        return switch (this) {
            case DRAFT -> next == CONFIRMED || next == CANCELLED;
            case CONFIRMED -> next == DELIVERED || next == CANCELLED;
            case DELIVERED, CANCELLED -> false;
        };
    }
}
