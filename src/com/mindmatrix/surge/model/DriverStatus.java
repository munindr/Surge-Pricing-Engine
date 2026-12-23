package com.mindmatrix.surge.model;

/** Whether a driver is currently accepting new rides. */
public enum DriverStatus {
    ON_DUTY("ON DUTY"),
    OFF_DUTY("OFF DUTY");

    private final String label;

    DriverStatus(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
