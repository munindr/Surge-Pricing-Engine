package com.mindmatrix.surge.model;

/** Weather at pickup time. Each condition maps to a surge factor in the pricing engine. */
public enum WeatherCondition {
    CLEAR("Clear"),
    RAIN("Rain"),
    HEAVY_RAIN("Heavy rain"),
    STORM("Storm");

    private final String label;

    WeatherCondition(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }

    /** Accepts "clear", "rain", "heavy_rain" / "heavy rain" and "storm". */
    public static WeatherCondition parse(String text) {
        if (text == null || text.isBlank()) {
            throw new IllegalArgumentException("Weather is required (clear, rain, heavy_rain or storm).");
        }
        String normalized = text.trim().toLowerCase().replace('-', '_').replace(' ', '_');
        return switch (normalized) {
            case "clear", "sunny" -> CLEAR;
            case "rain", "light_rain" -> RAIN;
            case "heavy_rain", "heavyrain" -> HEAVY_RAIN;
            case "storm", "thunderstorm" -> STORM;
            default -> throw new IllegalArgumentException(
                    "Unknown weather \"%s\". Use clear, rain, heavy_rain or storm.".formatted(text.trim()));
        };
    }
}
