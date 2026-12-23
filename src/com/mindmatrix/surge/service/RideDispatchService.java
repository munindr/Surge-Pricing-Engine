package com.mindmatrix.surge.service;

import com.mindmatrix.surge.model.Driver;
import com.mindmatrix.surge.model.DriverStatus;
import com.mindmatrix.surge.model.RideInput;
import com.mindmatrix.surge.model.RideRequest;
import com.mindmatrix.surge.model.TimeSlot;
import com.mindmatrix.surge.model.VehicleType;
import com.mindmatrix.surge.pricing.DemandSnapshot;
import com.mindmatrix.surge.pricing.FareBreakdown;
import com.mindmatrix.surge.pricing.PricingPolicy;
import com.mindmatrix.surge.pricing.SurgePricingEngine;
import com.mindmatrix.surge.util.TimeUtil;

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * In-memory dispatcher that prices each ride request and allocates a driver.
 *
 * <p><b>Demand snapshot.</b> When a request arrives its driver slot is computed
 * first (pickup start through travel time plus the pickup/hand-over buffer).
 * Then:</p>
 * <ul>
 *   <li>{@code availableDrivers} = on-duty drivers with no assigned ride overlapping that slot;</li>
 *   <li>{@code activeRequests} = assigned rides overlapping that slot, plus the new request.</li>
 * </ul>
 * <p>The ratio feeds the demand surge factor.</p>
 *
 * <p><b>Allocation.</b> Among the available drivers the least-loaded one is chosen
 * (fewest assigned rides, then fewest scheduled minutes, then registration order).
 * Because a candidate must have no overlapping assigned ride, a driver can never
 * be double-booked, while back-to-back rides that only touch at the boundary are
 * allowed. When no candidate exists the request is recorded as {@code REJECTED}.</p>
 */
public final class RideDispatchService {

    /** Fixed 10-minute pickup and hand-over buffer is part of the slot, not the billable time. */
    private static final int PICKUP_BUFFER_MINUTES = PricingPolicy.PICKUP_BUFFER_MINUTES;

    private final SurgePricingEngine pricingEngine;
    private final Map<String, Driver> drivers = new LinkedHashMap<>();
    private final Map<String, RideRequest> rides = new LinkedHashMap<>();
    private int nextDriverNumber = 1;
    private int nextRideNumber = 1;

    public RideDispatchService() {
        this(new SurgePricingEngine());
    }

    public RideDispatchService(SurgePricingEngine pricingEngine) {
        this.pricingEngine = Objects.requireNonNull(pricingEngine, "pricingEngine");
    }

    // ---- Drivers ------------------------------------------------------------

    /**
     * Registers a driver and assigns the next sequential ID (D1, D2, ...).
     *
     * @throws IllegalArgumentException when any field is blank or null
     */
    public Driver addDriver(String name, String vehicleNumber, VehicleType vehicleType, DriverStatus status) {
        String cleanName = requireText(name, "Driver name");
        String cleanVehicleNumber = requireText(vehicleNumber, "Vehicle number").toUpperCase(Locale.ROOT);
        if (vehicleType == null) {
            throw new IllegalArgumentException("Vehicle type is required.");
        }
        if (status == null) {
            throw new IllegalArgumentException("Duty status is required.");
        }
        String id = "D" + nextDriverNumber++;
        Driver driver = new Driver(id, cleanName, cleanVehicleNumber, vehicleType, status);
        drivers.put(id, driver);
        return driver;
    }

    /**
     * Changes whether a driver is accepting new rides. Existing assignments are kept.
     *
     * @throws IllegalArgumentException when the driver ID is unknown
     */
    public Driver setDriverStatus(String driverId, DriverStatus status) {
        Driver driver = getDriver(driverId);
        if (status == null) {
            throw new IllegalArgumentException("Duty status is required.");
        }
        driver.setStatus(status);
        return driver;
    }

    public Driver getDriver(String driverId) {
        String key = normalizeId(driverId);
        if (key.isEmpty()) {
            throw new IllegalArgumentException("Driver ID is required.");
        }
        Driver driver = drivers.get(key);
        if (driver == null) {
            throw new IllegalArgumentException("No driver found with ID \"" + key + "\".");
        }
        return driver;
    }

    public Optional<Driver> findDriver(String driverId) {
        if (driverId == null || driverId.isBlank()) {
            return Optional.empty();
        }
        return Optional.ofNullable(drivers.get(normalizeId(driverId)));
    }

    /** All drivers in registration order. */
    public List<Driver> getDrivers() {
        return List.copyOf(drivers.values());
    }

    /** Assigned rides held by one driver, ordered by start time. */
    public List<RideRequest> activeRidesForDriver(Driver driver) {
        Objects.requireNonNull(driver, "driver");
        return rides.values().stream()
                .filter(RideRequest::holdsDriverSlot)
                .filter(ride -> driver.getId().equals(ride.getAssignedDriverId()))
                .sorted(Comparator.comparingInt(ride -> ride.getSlot().getStartMinute()))
                .toList();
    }

    /** Total minutes this driver is committed for across all assigned rides. */
    public long scheduledMinutesForDriver(Driver driver) {
        return activeRidesForDriver(driver).stream()
                .mapToLong(ride -> ride.getSlot().durationMinutes())
                .sum();
    }

    /** True when the driver is on duty and has no assigned ride overlapping {@code slot}. */
    public boolean isDriverFreeFor(Driver driver, TimeSlot slot) {
        Objects.requireNonNull(driver, "driver");
        Objects.requireNonNull(slot, "slot");
        if (!driver.isOnDuty()) {
            return false;
        }
        for (RideRequest ride : rides.values()) {
            if (ride.holdsDriverSlot()
                    && driver.getId().equals(ride.getAssignedDriverId())
                    && ride.getSlot().overlaps(slot)) {
                return false;
            }
        }
        return true;
    }

    /** On-duty drivers who have no overlapping assigned ride during {@code slot}. */
    public List<Driver> freeDriversFor(TimeSlot slot) {
        Objects.requireNonNull(slot, "slot");
        return drivers.values().stream()
                .filter(driver -> isDriverFreeFor(driver, slot))
                .toList();
    }

    /** Assigned rides whose driver slot overlaps {@code slot}. */
    public List<RideRequest> activeRidesOverlapping(TimeSlot slot) {
        Objects.requireNonNull(slot, "slot");
        return rides.values().stream()
                .filter(RideRequest::holdsDriverSlot)
                .filter(ride -> ride.getSlot().overlaps(slot))
                .toList();
    }

    // ---- Ride requests ------------------------------------------------------

    /**
     * Prices the request using the current demand snapshot and immediately
     * allocates the best available driver. The request and its full pricing
     * breakdown are always recorded, even when it is rejected.
     */
    public RideRequest requestRide(RideInput input) {
        if (input == null) {
            throw new IllegalArgumentException("Ride request details are required.");
        }
        int travelMinutes = TimeUtil.travelMinutes(input.distanceKm(), PricingPolicy.AVERAGE_SPEED_KMH);
        TimeSlot slot = TimeSlot.of(input.pickupMinute(), travelMinutes + PICKUP_BUFFER_MINUTES);

        List<Driver> freeDrivers = freeDriversFor(slot);
        int activeRequests = activeRidesOverlapping(slot).size() + 1;
        DemandSnapshot demand = new DemandSnapshot(freeDrivers.size(), activeRequests);
        FareBreakdown fare = pricingEngine.calculate(input, demand);

        String rideId = "R" + nextRideNumber++;
        RideRequest ride;
        if (freeDrivers.isEmpty()) {
            ride = RideRequest.rejected(rideId, input, slot, fare, demand, describeNoDriver(slot));
        } else {
            Driver chosen = chooseLeastLoaded(freeDrivers);
            String note = describeAssignment(chosen, freeDrivers.size(), slot);
            ride = RideRequest.assigned(rideId, input, slot, fare, demand, chosen.getId(), note);
        }
        rides.put(rideId, ride);
        return ride;
    }

    /**
     * Cancels an assigned ride, releasing its driver's time slot.
     *
     * @throws IllegalArgumentException when the ride ID is unknown
     * @throws IllegalStateException    when the ride is not currently assigned
     */
    public RideRequest cancelRide(String rideId) {
        RideRequest ride = getRide(rideId);
        ride.cancel();
        return ride;
    }

    public RideRequest getRide(String rideId) {
        String key = normalizeId(rideId);
        if (key.isEmpty()) {
            throw new IllegalArgumentException("Ride ID is required.");
        }
        RideRequest ride = rides.get(key);
        if (ride == null) {
            throw new IllegalArgumentException("No ride request found with ID \"" + key + "\".");
        }
        return ride;
    }

    public Optional<RideRequest> findRide(String rideId) {
        if (rideId == null || rideId.isBlank()) {
            return Optional.empty();
        }
        return Optional.ofNullable(rides.get(normalizeId(rideId)));
    }

    /** All ride requests in arrival order. */
    public List<RideRequest> getRides() {
        return List.copyOf(rides.values());
    }

    public long onDutyDriverCount() {
        return drivers.values().stream().filter(Driver::isOnDuty).count();
    }

    public long activeRideCount() {
        return rides.values().stream().filter(RideRequest::holdsDriverSlot).count();
    }

    // ---- Allocation internals ----------------------------------------------

    /**
     * Picks the free driver with the fewest active rides; ties go to the driver
     * with fewer scheduled minutes, then to the earlier registered driver.
     */
    private Driver chooseLeastLoaded(List<Driver> candidates) {
        Driver best = null;
        int bestRideCount = Integer.MAX_VALUE;
        long bestMinutes = Long.MAX_VALUE;
        for (Driver candidate : candidates) {
            int rideCount = activeRidesForDriver(candidate).size();
            long minutes = scheduledMinutesForDriver(candidate);
            if (best == null || rideCount < bestRideCount
                    || (rideCount == bestRideCount && minutes < bestMinutes)) {
                best = candidate;
                bestRideCount = rideCount;
                bestMinutes = minutes;
            }
        }
        return best;
    }

    private String describeAssignment(Driver chosen, int freeDriverCount, TimeSlot slot) {
        int ridesHeld = activeRidesForDriver(chosen).size();
        long minutesHeld = scheduledMinutesForDriver(chosen);
        String load = ridesHeld + " assigned ride" + (ridesHeld == 1 ? "" : "s") + ", " + minutesHeld + " scheduled min";
        if (freeDriverCount == 1) {
            return "only free on-duty driver for " + slot.describe() + " (currently " + load + ").";
        }
        return "least-loaded of " + freeDriverCount + " free on-duty drivers for " + slot.describe()
                + " (" + load + " before this ride; ties go by driver order).";
    }

    private String describeNoDriver(TimeSlot slot) {
        return "No on-duty driver is free during " + slot.describe()
                + " (pickup + estimated travel + " + PICKUP_BUFFER_MINUTES + " min buffer).";
    }

    // ---- Small helpers ------------------------------------------------------

    private static String requireText(String value, String label) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(label + " is required.");
        }
        return value.trim().replaceAll("\\s+", " ");
    }

    private static String normalizeId(String id) {
        return id == null ? "" : id.trim().toUpperCase(Locale.ROOT);
    }
}
