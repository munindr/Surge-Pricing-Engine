package com.mindmatrix.surge.model;

/** Validated console input for one ride request. */
public record RideInput(
        String riderName,
        String pickupLocation,
        String dropLocation,
        double distanceKm,
        int pickupMinute,
        WeatherCondition weather,
        int flightDelayMinutes) {

    public static final double MAX_DISTANCE_KM = 500.0;
    public static final int MAX_FLIGHT_DELAY_MINUTES = 600;

    public RideInput {
        riderName = requireText(riderName, "Rider name");
        pickupLocation = requireText(pickupLocation, "Pickup location");
        dropLocation = requireText(dropLocation, "Drop location");
        if (Double.isNaN(distanceKm) || Double.isInfinite(distanceKm)
                || distanceKm <= 0 || distanceKm > MAX_DISTANCE_KM) {
            throw new IllegalArgumentException(
                    "Distance must be greater than 0 and at most " + (int) MAX_DISTANCE_KM + " km.");
        }
        if (pickupMinute < 0 || pickupMinute >= 24 * 60) {
            throw new IllegalArgumentException("Pickup time must be within a 24-hour day (00:00 to 23:59).");
        }
        if (weather == null) {
            throw new IllegalArgumentException("Weather condition is required.");
        }
        if (flightDelayMinutes < 0 || flightDelayMinutes > MAX_FLIGHT_DELAY_MINUTES) {
            throw new IllegalArgumentException(
                    "Flight delay must be between 0 and " + MAX_FLIGHT_DELAY_MINUTES + " minutes.");
        }
    }

    private static String requireText(String value, String label) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(label + " is required.");
        }
        return value.trim().replaceAll("\\s+", " ");
    }
}
