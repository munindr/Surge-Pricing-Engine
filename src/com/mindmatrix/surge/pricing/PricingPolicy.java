package com.mindmatrix.surge.pricing;

/**
 * Single source of truth for every fare and surge constant used by the engine.
 * Keeping the policy in one class makes the pricing rules easy to audit and tune.
 *
 * <p>All money values are in Indian rupees (Rs.). Distance bands and demand-ratio
 * bands are inclusive of their upper bound unless stated otherwise; time-of-day
 * windows are half-open {@code [start, end)}.</p>
 */
public final class PricingPolicy {

    private PricingPolicy() {
    }

    // ---- Base fare ---------------------------------------------------------
    /** Fixed flag-fall charge for every ride. */
    public static final double BASE_CHARGE = 40.0;
    /** Distance component per kilometre. */
    public static final double PER_KM_RATE = 13.0;
    /** Time component per minute of estimated travel. */
    public static final double PER_MINUTE_RATE = 1.5;
    /** Average city speed used to turn distance into an estimated travel time. */
    public static final double AVERAGE_SPEED_KMH = 30.0;
    /** Pickup and hand-over buffer added to travel time to form a driver's busy slot. */
    public static final int PICKUP_BUFFER_MINUTES = 10;

    // ---- Caps --------------------------------------------------------------
    /** The surge multiplier can never exceed this value (raw product is clamped). */
    public static final double MAX_SURGE_MULTIPLIER = 3.0;
    /** The final ride price can never exceed this amount. */
    public static final double MAX_FARE_CAP = 2000.0;

    // ---- 1. Distance bands (km, upper bound inclusive) ---------------------
    public static final double DISTANCE_BAND_1_KM = 5.0;
    public static final double DISTANCE_BAND_2_KM = 15.0;
    public static final double DISTANCE_BAND_3_KM = 30.0;
    /** Up to 5 km: local trip, no distance surge. */
    public static final double DISTANCE_MULT_SHORT = 1.00;
    /** Above 5 km and up to 15 km: medium trip. */
    public static final double DISTANCE_MULT_MEDIUM = 1.08;
    /** Above 15 km and up to 30 km: long trip. */
    public static final double DISTANCE_MULT_LONG = 1.15;
    /** Above 30 km: very long trip. */
    public static final double DISTANCE_MULT_VERY_LONG = 1.25;

    // ---- 2. Time-of-day bands (minutes from midnight) ----------------------
    public static final int MORNING_PEAK_START = 7 * 60;
    public static final int MORNING_PEAK_END = 10 * 60;
    public static final int EVENING_PEAK_START = 17 * 60;
    public static final int EVENING_PEAK_END = 21 * 60;
    /** Late-night window wraps around midnight: 22:00-24:00 and 00:00-05:00. */
    public static final int LATE_NIGHT_START = 22 * 60;
    public static final int LATE_NIGHT_END = 5 * 60;
    public static final double MORNING_PEAK_MULTIPLIER = 1.25;
    public static final double EVENING_PEAK_MULTIPLIER = 1.25;
    public static final double LATE_NIGHT_MULTIPLIER = 1.20;

    // ---- 3. Weather multipliers -------------------------------------------
    public static final double WEATHER_MULT_CLEAR = 1.00;
    public static final double WEATHER_MULT_RAIN = 1.20;
    public static final double WEATHER_MULT_HEAVY_RAIN = 1.35;
    public static final double WEATHER_MULT_STORM = 1.50;

    // ---- 4. Flight-delay bands (minutes, upper bound inclusive) -----------
    public static final int FLIGHT_DELAY_BAND_1 = 30;
    public static final int FLIGHT_DELAY_BAND_2 = 60;
    public static final double FLIGHT_DELAY_MULT_NONE = 1.00;
    public static final double FLIGHT_DELAY_MULT_1 = 1.08;
    public static final double FLIGHT_DELAY_MULT_2 = 1.15;
    public static final double FLIGHT_DELAY_MULT_3 = 1.20;

    // ---- 5. Demand ratio (free on-duty drivers / active overlapping requests)
    /** ratio >= 2.00: plenty of drivers. */
    public static final double DEMAND_RATIO_ABUNDANT = 2.0;
    /** ratio in [1.00, 2.00): balanced. */
    public static final double DEMAND_RATIO_BALANCED = 1.0;
    /** ratio in [0.50, 1.00): high demand. */
    public static final double DEMAND_RATIO_HIGH = 0.5;
    /** ratio in [0.25, 0.50): very high demand. */
    public static final double DEMAND_RATIO_TIGHT = 0.25;
    public static final double DEMAND_MULT_ABUNDANT = 1.00;
    public static final double DEMAND_MULT_BALANCED = 1.10;
    public static final double DEMAND_MULT_HIGH = 1.30;
    public static final double DEMAND_MULT_TIGHT = 1.55;
    /** ratio < 0.25: critical shortage (includes zero free drivers). */
    public static final double DEMAND_MULT_CRITICAL = 1.85;
}
