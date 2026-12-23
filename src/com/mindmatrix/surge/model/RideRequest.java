package com.mindmatrix.surge.model;

import com.mindmatrix.surge.pricing.DemandSnapshot;
import com.mindmatrix.surge.pricing.FareBreakdown;

import java.util.Objects;

/**
 * One ride request together with its quoted fare and allocation outcome.
 *
 * <p>A request is either assigned to a driver or rejected straight away, because
 * the dispatcher allocates every request automatically. The only later change is
 * cancellation, which releases the driver's time slot.</p>
 */
public final class RideRequest {

    private final String id;
    private final RideInput input;
    private final TimeSlot slot;
    private final FareBreakdown fare;
    private final DemandSnapshot demand;
    private final String assignedDriverId;
    private final String allocationNote;
    private final String rejectionReason;
    private RideStatus status;

    private RideRequest(
            String id,
            RideInput input,
            TimeSlot slot,
            FareBreakdown fare,
            DemandSnapshot demand,
            RideStatus status,
            String assignedDriverId,
            String allocationNote,
            String rejectionReason) {
        this.id = requireId(id);
        this.input = Objects.requireNonNull(input, "input");
        this.slot = Objects.requireNonNull(slot, "slot");
        this.fare = Objects.requireNonNull(fare, "fare");
        this.demand = Objects.requireNonNull(demand, "demand");
        this.status = Objects.requireNonNull(status, "status");
        this.assignedDriverId = assignedDriverId;
        this.allocationNote = allocationNote;
        this.rejectionReason = rejectionReason;
    }

    /** Creates a request that has been allocated to a driver. */
    public static RideRequest assigned(
            String id,
            RideInput input,
            TimeSlot slot,
            FareBreakdown fare,
            DemandSnapshot demand,
            String driverId,
            String allocationNote) {
        if (driverId == null || driverId.isBlank()) {
            throw new IllegalArgumentException("An assigned ride needs a driver ID.");
        }
        return new RideRequest(id, input, slot, fare, demand, RideStatus.ASSIGNED,
                driverId.trim(), allocationNote, null);
    }

    /** Creates a request for which no free on-duty driver could be found. */
    public static RideRequest rejected(
            String id,
            RideInput input,
            TimeSlot slot,
            FareBreakdown fare,
            DemandSnapshot demand,
            String rejectionReason) {
        if (rejectionReason == null || rejectionReason.isBlank()) {
            throw new IllegalArgumentException("A rejected ride needs a reason.");
        }
        return new RideRequest(id, input, slot, fare, demand, RideStatus.REJECTED,
                null, null, rejectionReason.trim());
    }

    /**
     * Cancels an assigned request, releasing the driver's slot.
     *
     * @throws IllegalStateException if the request is not currently assigned
     */
    public void cancel() {
        if (status != RideStatus.ASSIGNED) {
            throw new IllegalStateException(
                    "Ride " + id + " is " + status + " and cannot be cancelled.");
        }
        status = RideStatus.CANCELLED;
    }

    public String getId() {
        return id;
    }

    public RideInput getInput() {
        return input;
    }

    /** Driver's busy window: pickup start through travel time plus the pickup/hand-over buffer. */
    public TimeSlot getSlot() {
        return slot;
    }

    public FareBreakdown getFare() {
        return fare;
    }

    public DemandSnapshot getDemand() {
        return demand;
    }

    public RideStatus getStatus() {
        return status;
    }

    /** ID of the allocated driver, or {@code null} when the request was rejected. */
    public String getAssignedDriverId() {
        return assignedDriverId;
    }

    /** Why this driver was chosen; {@code null} for rejected requests. */
    public String getAllocationNote() {
        return allocationNote;
    }

    public String getRejectionReason() {
        return rejectionReason;
    }

    /** True while this ride occupies its driver's time slot. */
    public boolean holdsDriverSlot() {
        return status.holdsDriverSlot();
    }

    private static String requireId(String id) {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("Ride ID is required.");
        }
        return id.trim();
    }
}
