package com.mindmatrix.surge.pricing;

import com.mindmatrix.surge.model.RideInput;
import com.mindmatrix.surge.model.WeatherCondition;
import com.mindmatrix.surge.util.Format;
import com.mindmatrix.surge.util.TimeUtil;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Objects;

import static com.mindmatrix.surge.pricing.PricingPolicy.AVERAGE_SPEED_KMH;
import static com.mindmatrix.surge.pricing.PricingPolicy.BASE_CHARGE;
import static com.mindmatrix.surge.pricing.PricingPolicy.DEMAND_MULT_ABUNDANT;
import static com.mindmatrix.surge.pricing.PricingPolicy.DEMAND_MULT_BALANCED;
import static com.mindmatrix.surge.pricing.PricingPolicy.DEMAND_MULT_CRITICAL;
import static com.mindmatrix.surge.pricing.PricingPolicy.DEMAND_MULT_HIGH;
import static com.mindmatrix.surge.pricing.PricingPolicy.DEMAND_MULT_TIGHT;
import static com.mindmatrix.surge.pricing.PricingPolicy.DEMAND_RATIO_ABUNDANT;
import static com.mindmatrix.surge.pricing.PricingPolicy.DEMAND_RATIO_BALANCED;
import static com.mindmatrix.surge.pricing.PricingPolicy.DEMAND_RATIO_HIGH;
import static com.mindmatrix.surge.pricing.PricingPolicy.DEMAND_RATIO_TIGHT;
import static com.mindmatrix.surge.pricing.PricingPolicy.DISTANCE_BAND_1_KM;
import static com.mindmatrix.surge.pricing.PricingPolicy.DISTANCE_BAND_2_KM;
import static com.mindmatrix.surge.pricing.PricingPolicy.DISTANCE_BAND_3_KM;
import static com.mindmatrix.surge.pricing.PricingPolicy.DISTANCE_MULT_LONG;
import static com.mindmatrix.surge.pricing.PricingPolicy.DISTANCE_MULT_MEDIUM;
import static com.mindmatrix.surge.pricing.PricingPolicy.DISTANCE_MULT_SHORT;
import static com.mindmatrix.surge.pricing.PricingPolicy.DISTANCE_MULT_VERY_LONG;
import static com.mindmatrix.surge.pricing.PricingPolicy.EVENING_PEAK_END;
import static com.mindmatrix.surge.pricing.PricingPolicy.EVENING_PEAK_MULTIPLIER;
import static com.mindmatrix.surge.pricing.PricingPolicy.EVENING_PEAK_START;
import static com.mindmatrix.surge.pricing.PricingPolicy.FLIGHT_DELAY_BAND_1;
import static com.mindmatrix.surge.pricing.PricingPolicy.FLIGHT_DELAY_BAND_2;
import static com.mindmatrix.surge.pricing.PricingPolicy.FLIGHT_DELAY_MULT_1;
import static com.mindmatrix.surge.pricing.PricingPolicy.FLIGHT_DELAY_MULT_2;
import static com.mindmatrix.surge.pricing.PricingPolicy.FLIGHT_DELAY_MULT_3;
import static com.mindmatrix.surge.pricing.PricingPolicy.FLIGHT_DELAY_MULT_NONE;
import static com.mindmatrix.surge.pricing.PricingPolicy.LATE_NIGHT_END;
import static com.mindmatrix.surge.pricing.PricingPolicy.LATE_NIGHT_MULTIPLIER;
import static com.mindmatrix.surge.pricing.PricingPolicy.LATE_NIGHT_START;
import static com.mindmatrix.surge.pricing.PricingPolicy.MAX_FARE_CAP;
import static com.mindmatrix.surge.pricing.PricingPolicy.MAX_SURGE_MULTIPLIER;
import static com.mindmatrix.surge.pricing.PricingPolicy.MORNING_PEAK_END;
import static com.mindmatrix.surge.pricing.PricingPolicy.MORNING_PEAK_MULTIPLIER;
import static com.mindmatrix.surge.pricing.PricingPolicy.MORNING_PEAK_START;
import static com.mindmatrix.surge.pricing.PricingPolicy.PER_KM_RATE;
import static com.mindmatrix.surge.pricing.PricingPolicy.PER_MINUTE_RATE;
import static com.mindmatrix.surge.pricing.PricingPolicy.WEATHER_MULT_CLEAR;
import static com.mindmatrix.surge.pricing.PricingPolicy.WEATHER_MULT_HEAVY_RAIN;
import static com.mindmatrix.surge.pricing.PricingPolicy.WEATHER_MULT_RAIN;
import static com.mindmatrix.surge.pricing.PricingPolicy.WEATHER_MULT_STORM;

/**
 * Stateless dynamic fare calculator.
 *
 * <p>Fare pipeline:</p>
 * <ol>
 *   <li>Base fare = flag-fall + (km x per-km rate) + (estimated minutes x per-minute rate).</li>
 *   <li>Five independent surge factors: distance band, time of day, weather, flight delay, demand ratio.</li>
 *   <li>Raw multiplier = product of the factors; it is clamped at {@link PricingPolicy#MAX_SURGE_MULTIPLIER}.</li>
 *   <li>Surged fare = base fare x applied multiplier, rounded to the nearest rupee.</li>
 *   <li>Final price = min(surged fare, {@link PricingPolicy#MAX_FARE_CAP}).</li>
 * </ol>
 */
public final class SurgePricingEngine {

    /**
     * Calculates the complete, explainable fare for one ride request.
     *
     * @param ride   validated ride request
     * @param demand snapshot of driver availability and competing requests for the requested slot
     * @return immutable breakdown with every intermediate value
     */
    public FareBreakdown calculate(RideInput ride, DemandSnapshot demand) {
        Objects.requireNonNull(ride, "ride");
        Objects.requireNonNull(demand, "demand");

        int travelMinutes = TimeUtil.travelMinutes(ride.distanceKm(), AVERAGE_SPEED_KMH);
        double distanceCharge = Format.round2(ride.distanceKm() * PER_KM_RATE);
        double timeCharge = Format.round2(travelMinutes * PER_MINUTE_RATE);
        double baseFare = Format.round2(BASE_CHARGE + distanceCharge + timeCharge);

        List<PricingFactor> factors = List.of(
                distanceFactor(ride.distanceKm()),
                timeOfDayFactor(ride.pickupMinute()),
                weatherFactor(ride.weather()),
                flightDelayFactor(ride.flightDelayMinutes()),
                demandFactor(demand));

        BigDecimal product = BigDecimal.ONE;
        for (PricingFactor factor : factors) {
            product = product.multiply(BigDecimal.valueOf(factor.multiplier()));
        }
        BigDecimal rawRounded = product.setScale(4, RoundingMode.HALF_UP);
        BigDecimal multiplierCap = BigDecimal.valueOf(MAX_SURGE_MULTIPLIER);
        boolean multiplierCapApplied = rawRounded.compareTo(multiplierCap) > 0;
        BigDecimal appliedMultiplier = multiplierCapApplied ? multiplierCap : rawRounded;

        BigDecimal surgedExact = BigDecimal.valueOf(baseFare).multiply(appliedMultiplier);
        double surgedFare = surgedExact.setScale(4, RoundingMode.HALF_UP).doubleValue();
        long surgedRupees = surgedExact.setScale(0, RoundingMode.HALF_UP).longValue();

        long fareCap = Math.round(MAX_FARE_CAP);
        boolean fareCapApplied = surgedRupees > fareCap;
        long finalFare = fareCapApplied ? fareCap : surgedRupees;

        return new FareBreakdown(
                BASE_CHARGE,
                ride.distanceKm(),
                PER_KM_RATE,
                distanceCharge,
                travelMinutes,
                PER_MINUTE_RATE,
                timeCharge,
                baseFare,
                factors,
                rawRounded.doubleValue(),
                appliedMultiplier.doubleValue(),
                multiplierCapApplied,
                MAX_SURGE_MULTIPLIER,
                surgedFare,
                MAX_FARE_CAP,
                fareCapApplied,
                finalFare);
    }

    // ---- 1. Distance --------------------------------------------------------

    private PricingFactor distanceFactor(double distanceKm) {
        String distance = Format.fixed(distanceKm, 1) + " km";
        if (distanceKm <= DISTANCE_BAND_1_KM) {
            return new PricingFactor("Distance", distance + " (0-5 km, local trip)", DISTANCE_MULT_SHORT);
        }
        if (distanceKm <= DISTANCE_BAND_2_KM) {
            return new PricingFactor("Distance", distance + " (5-15 km, medium trip)", DISTANCE_MULT_MEDIUM);
        }
        if (distanceKm <= DISTANCE_BAND_3_KM) {
            return new PricingFactor("Distance", distance + " (15-30 km, long trip)", DISTANCE_MULT_LONG);
        }
        return new PricingFactor("Distance", distance + " (>30 km, very long trip)", DISTANCE_MULT_VERY_LONG);
    }

    // ---- 2. Time of day -----------------------------------------------------

    private PricingFactor timeOfDayFactor(int pickupMinute) {
        String clock = TimeUtil.formatMinute(pickupMinute);
        if (pickupMinute >= MORNING_PEAK_START && pickupMinute < MORNING_PEAK_END) {
            return new PricingFactor("Time of day", clock + " morning peak (07:00-10:00)", MORNING_PEAK_MULTIPLIER);
        }
        if (pickupMinute >= EVENING_PEAK_START && pickupMinute < EVENING_PEAK_END) {
            return new PricingFactor("Time of day", clock + " evening peak (17:00-21:00)", EVENING_PEAK_MULTIPLIER);
        }
        if (pickupMinute >= LATE_NIGHT_START || pickupMinute < LATE_NIGHT_END) {
            return new PricingFactor("Time of day", clock + " late night (22:00-05:00)", LATE_NIGHT_MULTIPLIER);
        }
        return new PricingFactor("Time of day", clock + " off-peak (no time surge)", 1.00);
    }

    // ---- 3. Weather ---------------------------------------------------------

    private PricingFactor weatherFactor(WeatherCondition weather) {
        return switch (weather) {
            case CLEAR -> new PricingFactor("Weather", weather.getLabel(), WEATHER_MULT_CLEAR);
            case RAIN -> new PricingFactor("Weather", weather.getLabel(), WEATHER_MULT_RAIN);
            case HEAVY_RAIN -> new PricingFactor("Weather", weather.getLabel(), WEATHER_MULT_HEAVY_RAIN);
            case STORM -> new PricingFactor("Weather", weather.getLabel(), WEATHER_MULT_STORM);
        };
    }

    // ---- 4. Flight delay ----------------------------------------------------

    private PricingFactor flightDelayFactor(int delayMinutes) {
        if (delayMinutes <= 0) {
            return new PricingFactor("Flight delay", "No flight delay", FLIGHT_DELAY_MULT_NONE);
        }
        if (delayMinutes <= FLIGHT_DELAY_BAND_1) {
            return new PricingFactor("Flight delay", delayMinutes + " min delay (1-30 min band)", FLIGHT_DELAY_MULT_1);
        }
        if (delayMinutes <= FLIGHT_DELAY_BAND_2) {
            return new PricingFactor("Flight delay", delayMinutes + " min delay (31-60 min band)", FLIGHT_DELAY_MULT_2);
        }
        return new PricingFactor("Flight delay", delayMinutes + " min delay (above 60 min band)", FLIGHT_DELAY_MULT_3);
    }

    // ---- 5. Demand ratio ----------------------------------------------------

    private PricingFactor demandFactor(DemandSnapshot demand) {
        double ratio = demand.ratio();
        String detail = demand.availableDrivers() + " on-duty free / " + demand.activeRequests()
                + " active (ratio " + Format.fixed(ratio, 2) + ")";
        if (ratio >= DEMAND_RATIO_ABUNDANT) {
            return new PricingFactor("Demand", detail, DEMAND_MULT_ABUNDANT);
        }
        if (ratio >= DEMAND_RATIO_BALANCED) {
            return new PricingFactor("Demand", detail, DEMAND_MULT_BALANCED);
        }
        if (ratio >= DEMAND_RATIO_HIGH) {
            return new PricingFactor("Demand", detail, DEMAND_MULT_HIGH);
        }
        if (ratio >= DEMAND_RATIO_TIGHT) {
            return new PricingFactor("Demand", detail, DEMAND_MULT_TIGHT);
        }
        return new PricingFactor("Demand", detail, DEMAND_MULT_CRITICAL);
    }
}
