package com.greenerp.core.invoice;

public enum InvoiceStatus {
    ISSUED("émise"),
    PAID("payée"),
    CANCELLED("annulée");

    private final String label;

    InvoiceStatus(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }

    public boolean canTransitionTo(InvoiceStatus next) {
        return switch (this) {
            case ISSUED -> next == PAID || next == CANCELLED;
            case PAID, CANCELLED -> false;
        };
    }
}
