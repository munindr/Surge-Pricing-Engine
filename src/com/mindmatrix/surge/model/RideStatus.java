package com.mindmatrix.surge.model;

/** Lifecycle of a ride request handled by the engine. */
public enum RideStatus {
    /** A driver was allocated and is holding the requested time slot. */
    ASSIGNED,
    /** The rider cancelled; the driver's time slot is released. */
    CANCELLED,
    /** No on-duty driver was free in the requested time slot. */
    REJECTED;

    /** Only an assigned ride occupies its driver's schedule. */
    public boolean holdsDriverSlot() {
        return this == ASSIGNED;
    }
}
