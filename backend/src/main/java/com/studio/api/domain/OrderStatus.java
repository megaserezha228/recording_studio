package com.studio.api.domain;

public enum OrderStatus {
    CREATED, CONFIRMED, IN_PROGRESS, COMPLETED, CANCELLED;

    public boolean permits(OrderStatus next) {
        return next == this || switch (this) {
            case CREATED -> next == CONFIRMED || next == CANCELLED;
            case CONFIRMED -> next == IN_PROGRESS || next == CANCELLED;
            case IN_PROGRESS -> next == COMPLETED || next == CANCELLED;
            case COMPLETED, CANCELLED -> false;
        };
    }
}
