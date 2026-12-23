package com.mindmatrix.surge.pricing;

/**
 * Demand seen by the pricing engine at the moment a new ride request is quoted.
 *
 * @param availableDrivers on-duty drivers with no assigned ride overlapping the requested slot
 * @param activeRequests   existing active rides overlapping the slot, plus the new request itself
 */
public record DemandSnapshot(int availableDrivers, int activeRequests) {

    public DemandSnapshot {
        if (availableDrivers < 0) {
            throw new IllegalArgumentException("Available drivers cannot be negative.");
        }
        if (activeRequests < 1) {
            throw new IllegalArgumentException("At least the new request itself must be counted.");
        }
    }

    /** Free on-duty drivers divided by active requests competing for the same slot. */
    public double ratio() {
        return (double) availableDrivers / (double) activeRequests;
    }
}
