package com.dms.order.enums;

public enum OrderStatus {
    OMS_RECEIVED,
    STORE_NOTIFIED,
    PACKAGE_READY,
    READY_TO_DISPATCH,
    DRIVER_ASSIGNED,
    DRIVER_ACCEPTED,
    PICKUP_IN_PROGRESS,
    PICKED_UP,
    IN_TRANSIT,
    NEAR_DESTINATION,
    DELIVERED,
    DELIVERY_FAILED,
    RESCHEDULED,
    CANCELLED,
    RETURNED_TO_STORE;

    /** Returns true if this status is a terminal state — no further transitions allowed */
    public boolean isTerminal() {
        return this == DELIVERED || this == CANCELLED || this == RETURNED_TO_STORE;
    }

    /** Returns true if this status means the order is actively with a driver */
    public boolean isWithDriver() {
        return this == DRIVER_ACCEPTED || this == PICKUP_IN_PROGRESS
                || this == PICKED_UP || this == IN_TRANSIT
                || this == NEAR_DESTINATION;
    }
}
