package com.dms.order.entity;

import com.dms.order.enums.OrderStatus;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

/**
 * Defines every legal status transition in the delivery lifecycle.
 *
 * OMS_RECEIVED → STORE_NOTIFIED → PACKAGE_READY → READY_TO_DISPATCH
 *   → DRIVER_ASSIGNED → DRIVER_ACCEPTED → PICKUP_IN_PROGRESS → PICKED_UP
 *   → IN_TRANSIT → NEAR_DESTINATION → DELIVERED
 *
 * Failure paths:
 *   Any active status → CANCELLED (by admin)
 *   IN_TRANSIT / NEAR_DESTINATION → DELIVERY_FAILED → RESCHEDULED | RETURNED_TO_STORE
 *   DELIVERY_FAILED → DRIVER_ASSIGNED  (retry attempt)
 */
public final class StatusTransitionValidator {

    private static final Map<OrderStatus, Set<OrderStatus>> ALLOWED =
            new EnumMap<>(OrderStatus.class);

    static {
        ALLOWED.put(OrderStatus.OMS_RECEIVED,        EnumSet.of(OrderStatus.STORE_NOTIFIED, OrderStatus.CANCELLED));
        ALLOWED.put(OrderStatus.STORE_NOTIFIED,      EnumSet.of(OrderStatus.PACKAGE_READY, OrderStatus.CANCELLED));
        ALLOWED.put(OrderStatus.PACKAGE_READY,       EnumSet.of(OrderStatus.READY_TO_DISPATCH, OrderStatus.CANCELLED));
        ALLOWED.put(OrderStatus.READY_TO_DISPATCH,   EnumSet.of(OrderStatus.DRIVER_ASSIGNED, OrderStatus.CANCELLED));
        ALLOWED.put(OrderStatus.DRIVER_ASSIGNED,     EnumSet.of(OrderStatus.DRIVER_ACCEPTED, OrderStatus.READY_TO_DISPATCH, OrderStatus.CANCELLED));
        ALLOWED.put(OrderStatus.DRIVER_ACCEPTED,     EnumSet.of(OrderStatus.PICKUP_IN_PROGRESS, OrderStatus.READY_TO_DISPATCH, OrderStatus.CANCELLED));
        ALLOWED.put(OrderStatus.PICKUP_IN_PROGRESS,  EnumSet.of(OrderStatus.PICKED_UP, OrderStatus.CANCELLED));
        ALLOWED.put(OrderStatus.PICKED_UP,           EnumSet.of(OrderStatus.IN_TRANSIT));
        ALLOWED.put(OrderStatus.IN_TRANSIT,          EnumSet.of(OrderStatus.NEAR_DESTINATION, OrderStatus.DELIVERY_FAILED));
        ALLOWED.put(OrderStatus.NEAR_DESTINATION,    EnumSet.of(OrderStatus.DELIVERED, OrderStatus.DELIVERY_FAILED));
        ALLOWED.put(OrderStatus.DELIVERY_FAILED,     EnumSet.of(OrderStatus.RESCHEDULED, OrderStatus.RETURNED_TO_STORE, OrderStatus.DRIVER_ASSIGNED));
        ALLOWED.put(OrderStatus.RESCHEDULED,         EnumSet.of(OrderStatus.DRIVER_ASSIGNED, OrderStatus.CANCELLED));
        // Terminal states — no outbound transitions
        ALLOWED.put(OrderStatus.DELIVERED,           EnumSet.noneOf(OrderStatus.class));
        ALLOWED.put(OrderStatus.CANCELLED,           EnumSet.noneOf(OrderStatus.class));
        ALLOWED.put(OrderStatus.RETURNED_TO_STORE,   EnumSet.noneOf(OrderStatus.class));
    }

    private StatusTransitionValidator() {}

    public static boolean isValid(OrderStatus from, OrderStatus to) {
        Set<OrderStatus> allowed = ALLOWED.get(from);
        return allowed != null && allowed.contains(to);
    }

    public static Set<OrderStatus> getAllowedTransitions(OrderStatus from) {
        return ALLOWED.getOrDefault(from, EnumSet.noneOf(OrderStatus.class));
    }
}
