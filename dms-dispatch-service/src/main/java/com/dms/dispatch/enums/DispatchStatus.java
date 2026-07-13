package com.dms.dispatch.enums;

public enum DispatchStatus {
    PENDING,        // received, not yet processed
    IN_PROGRESS,    // actively sending offers
    ASSIGNED,       // driver accepted — done
    FAILED,         // exhausted all options
    CANCELLED,      // order cancelled upstream
    ESCALATED;      // needs manual intervention

    public boolean isTerminal() {
        return this == ASSIGNED || this == FAILED || this == CANCELLED || this == ESCALATED;
    }
}
