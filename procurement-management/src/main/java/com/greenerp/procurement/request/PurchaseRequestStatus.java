package com.greenerp.procurement.request;

public enum PurchaseRequestStatus {
    PENDING_VALIDATION,
    VALIDATED,
    ORDERED,
    CANCELLED;

    public boolean canTransitionTo(PurchaseRequestStatus next) {
        return switch (this) {
            case PENDING_VALIDATION -> next == VALIDATED || next == CANCELLED;
            case VALIDATED -> next == ORDERED || next == CANCELLED;
            case ORDERED, CANCELLED -> false;
        };
    }
}
