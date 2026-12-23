package com.mindmatrix.surge.model;

import java.util.Objects;

/** A cab driver who can be allocated to rides while on duty. */
public final class Driver {

    private final String id;
    private final String name;
    private final String vehicleNumber;
    private final VehicleType vehicleType;
    private DriverStatus status;

    public Driver(String id, String name, String vehicleNumber, VehicleType vehicleType, DriverStatus status) {
        this.id = Objects.requireNonNull(id, "id");
        this.name = Objects.requireNonNull(name, "name");
        this.vehicleNumber = Objects.requireNonNull(vehicleNumber, "vehicleNumber");
        this.vehicleType = Objects.requireNonNull(vehicleType, "vehicleType");
        this.status = Objects.requireNonNull(status, "status");
    }

    public String getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getVehicleNumber() {
        return vehicleNumber;
    }

    public VehicleType getVehicleType() {
        return vehicleType;
    }

    public DriverStatus getStatus() {
        return status;
    }

    public void setStatus(DriverStatus status) {
        this.status = Objects.requireNonNull(status, "status");
    }

    public boolean isOnDuty() {
        return status == DriverStatus.ON_DUTY;
    }

    /** Short label for messages, e.g. {@code D1 Ramesh Kumar (Sedan, KA 01 AB 1234)}. */
    public String describe() {
        return id + " " + name + " (" + vehicleType.getLabel() + ", " + vehicleNumber + ")";
    }
}
