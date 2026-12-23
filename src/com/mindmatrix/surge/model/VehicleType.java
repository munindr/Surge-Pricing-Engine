package com.mindmatrix.surge.model;

/** Vehicle category of a driver's cab. */
public enum VehicleType {
    HATCHBACK("Hatchback"),
    SEDAN("Sedan"),
    SUV("SUV"),
    TEMPO_TRAVELLER("Tempo Traveller");

    private final String label;

    VehicleType(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }

    /** Accepts short console-friendly values such as "suv", "tempo" or "tempo_traveller". */
    public static VehicleType parse(String text) {
        if (text == null || text.isBlank()) {
            throw new IllegalArgumentException("Vehicle type is required (hatchback, sedan, suv or tempo).");
        }
        String normalized = text.trim().toLowerCase().replace('-', '_').replace(' ', '_');
        return switch (normalized) {
            case "hatchback", "hatch" -> HATCHBACK;
            case "sedan" -> SEDAN;
            case "suv" -> SUV;
            case "tempo", "tempo_traveller", "tempotraveller" -> TEMPO_TRAVELLER;
            default -> throw new IllegalArgumentException(
                    "Unknown vehicle type \"%s\". Use hatchback, sedan, suv or tempo.".formatted(text.trim()));
        };
    }
}
