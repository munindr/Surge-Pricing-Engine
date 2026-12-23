package com.mindmatrix.surge;

import com.mindmatrix.surge.model.Driver;
import com.mindmatrix.surge.model.DriverStatus;
import com.mindmatrix.surge.model.RideInput;
import com.mindmatrix.surge.model.RideRequest;
import com.mindmatrix.surge.model.RideStatus;
import com.mindmatrix.surge.model.TimeSlot;
import com.mindmatrix.surge.model.VehicleType;
import com.mindmatrix.surge.model.WeatherCondition;
import com.mindmatrix.surge.pricing.DemandSnapshot;
import com.mindmatrix.surge.pricing.FareBreakdown;
import com.mindmatrix.surge.pricing.PricingPolicy;
import com.mindmatrix.surge.pricing.SurgePricingEngine;
import com.mindmatrix.surge.service.DemoScenario;
import com.mindmatrix.surge.service.RideDispatchService;
import com.mindmatrix.surge.ui.ConsoleApp;
import com.mindmatrix.surge.util.Format;
import com.mindmatrix.surge.util.Parsers;
import com.mindmatrix.surge.util.TimeUtil;

import java.io.PrintWriter;
import java.io.StringReader;
import java.io.StringWriter;
import java.util.Objects;

/**
 * Dependency-free self-test suite for the engine, dispatcher and console UI.
 * Run with: java -cp "out;out-test" com.mindmatrix.surge.EngineSelfTest
 */
public final class EngineSelfTest {

    private static final SurgePricingEngine ENGINE = new SurgePricingEngine();
    private static int checks = 0;
    private static int failures = 0;

    private EngineSelfTest() {
    }

    public static void main(String[] args) {
        testTimeSlot();
        testTimeUtil();
        testParsers();
        testFormatting();
        testModelValidationAndEnums();
        testDistanceBands();
        testTimeOfDayBands();
        testWeatherAndFlightDelayBands();
        testDemandRatioBands();
        testFarePipelineAndCaps();
        testFareCapNeverExceeded();
        testDriverRegistrationValidation();
        testAllocationConflictAndDemand();
        testLeastLoadedDriverSelection();
        testSlotBoundariesAndCancellation();
        testDriverDutyStatus();
        testDemoScenario();
        testConsoleManualFlow();
        testConsoleValidationAndEof();

        System.out.println();
        System.out.println("Checks run   : " + checks);
        System.out.println("Checks failed: " + failures);
        if (failures > 0) {
            System.out.println("RESULT: FAILED");
            System.exit(1);
        }
        System.out.println("RESULT: ALL TESTS PASSED");
    }

    // ---- 1. TimeSlot --------------------------------------------------------

    private static void testTimeSlot() {
        TimeSlot tenToTenThirty = new TimeSlot(10 * 60, 10 * 60 + 30);
        check(tenToTenThirty.overlaps(new TimeSlot(10 * 60 + 15, 10 * 60 + 45)), "overlapping windows detected");
        check(tenToTenThirty.overlaps(new TimeSlot(9 * 60 + 45, 10 * 60 + 15)), "earlier overlapping window detected");
        check(!tenToTenThirty.overlaps(new TimeSlot(10 * 60 + 30, 11 * 60)), "touching at end is not an overlap");
        check(!tenToTenThirty.overlaps(new TimeSlot(9 * 60 + 30, 10 * 60)), "touching at start is not an overlap");
        check(!tenToTenThirty.overlaps(null), "null window is not an overlap");
        check(tenToTenThirty.equals(new TimeSlot(600, 630)), "TimeSlot equality");
        check(tenToTenThirty.hashCode() == new TimeSlot(600, 630).hashCode(), "TimeSlot hashCode");
        checkEquals(tenToTenThirty.describe(), "10:00-10:30", "TimeSlot.describe");
        checkEquals(TimeSlot.of(600, 30).describe(), "10:00-10:30", "TimeSlot.of(start, duration)");
        checkEquals(TimeSlot.of(600, 30).durationMinutes(), 30, "durationMinutes");

        TimeSlot late = new TimeSlot(23 * 60 + 15, 24 * 60 + 1);
        check(late.overlaps(new TimeSlot(23 * 60 + 50, 24 * 60 + 20)), "window past midnight overlaps");
        checkEquals(late.describe(), "23:15-00:01 (+1d)", "window past midnight formatting");

        checkThrows(IllegalArgumentException.class, () -> new TimeSlot(-1, 10), "negative start");
        checkThrows(IllegalArgumentException.class, () -> new TimeSlot(24 * 60, 24 * 60 + 10), "start at 24:00");
        checkThrows(IllegalArgumentException.class, () -> new TimeSlot(600, 600), "zero-length window");
        checkThrows(IllegalArgumentException.class, () -> new TimeSlot(700, 600), "end before start");
        checkThrows(IllegalArgumentException.class, () -> TimeSlot.of(600, 0), "zero duration");
        checkThrows(IllegalArgumentException.class, () -> TimeSlot.of(600, -5), "negative duration");
    }

    // ---- 2. TimeUtil --------------------------------------------------------

    private static void testTimeUtil() {
        checkEquals(TimeUtil.parseClock("18:30"), 1110, "parse 18:30");
        checkEquals(TimeUtil.parseClock("7:05"), 425, "parse 7:05");
        checkEquals(TimeUtil.parseClock(" 00:00 "), 0, "parse 00:00");
        checkEquals(TimeUtil.parseClock("23:59"), 1439, "parse 23:59");
        checkThrows(IllegalArgumentException.class, () -> TimeUtil.parseClock("24:00"), "parse 24:00");
        checkThrows(IllegalArgumentException.class, () -> TimeUtil.parseClock("18:60"), "parse 18:60");
        checkThrows(IllegalArgumentException.class, () -> TimeUtil.parseClock("1830"), "parse 1830");
        checkThrows(IllegalArgumentException.class, () -> TimeUtil.parseClock("ab:cd"), "parse ab:cd");
        checkThrows(IllegalArgumentException.class, () -> TimeUtil.parseClock(""), "parse blank");
        checkThrows(IllegalArgumentException.class, () -> TimeUtil.parseClock(null), "parse null");

        checkEquals(TimeUtil.formatMinute(1110), "18:30", "format 18:30");
        checkEquals(TimeUtil.formatMinute(0), "00:00", "format 00:00");
        checkEquals(TimeUtil.formatMinute(1441), "00:01 (+1d)", "format past midnight");
        checkEquals(TimeUtil.formatMinute(23 * 60 + 15), "23:15", "format 23:15");

        checkEquals(TimeUtil.travelMinutes(24.5, 30), 49, "travel minutes 24.5 km");
        checkEquals(TimeUtil.travelMinutes(8.0, 30), 16, "travel minutes 8 km");
        checkEquals(TimeUtil.travelMinutes(14.0, 30), 28, "travel minutes 14 km avoids floating point bump");
        checkEquals(TimeUtil.travelMinutes(0.1, 30), 1, "travel minutes minimum one minute");
        checkEquals(TimeUtil.travelMinutes(70.0, 30), 140, "travel minutes 70 km");
        checkThrows(IllegalArgumentException.class, () -> TimeUtil.travelMinutes(0, 30), "zero distance");
        checkThrows(IllegalArgumentException.class, () -> TimeUtil.travelMinutes(5, 0), "zero speed");
    }

    // ---- 3. Parsers ---------------------------------------------------------

    private static void testParsers() {
        checkEquals(Parsers.parseInt(" 12 ", 0, 20, "Age"), 12, "parseInt valid");
        checkThrows(IllegalArgumentException.class, () -> Parsers.parseInt("abc", 0, 20, "Age"), "parseInt letters");
        checkThrows(IllegalArgumentException.class, () -> Parsers.parseInt("21", 0, 20, "Age"), "parseInt above max");
        checkThrows(IllegalArgumentException.class, () -> Parsers.parseInt("", 0, 20, "Age"), "parseInt blank");

        checkEquals(Parsers.parseDouble("24.5", 0.1, 500, "Distance"), 24.5, "parseDouble valid");
        checkThrows(IllegalArgumentException.class, () -> Parsers.parseDouble("abc", 0.1, 500, "Distance"), "parseDouble letters");
        checkThrows(IllegalArgumentException.class, () -> Parsers.parseDouble("NaN", 0.1, 500, "Distance"), "parseDouble NaN");
        checkThrows(IllegalArgumentException.class, () -> Parsers.parseDouble("Infinity", 0.1, 500, "Distance"), "parseDouble Infinity");
        checkThrows(IllegalArgumentException.class, () -> Parsers.parseDouble("501", 0.1, 500, "Distance"), "parseDouble above max");

        checkEquals(Parsers.parseRequiredText("  Aarav   Mehta ", "Rider name"), "Aarav Mehta", "parseRequiredText trims and collapses spaces");
        checkThrows(IllegalArgumentException.class, () -> Parsers.parseRequiredText("   ", "Rider name"), "parseRequiredText blank");
        checkThrows(IllegalArgumentException.class, () -> Parsers.parseRequiredText(null, "Rider name"), "parseRequiredText null");
    }

    // ---- 4. Formatting ------------------------------------------------------

    private static void testFormatting() {
        checkEquals(Format.money(181), "Rs. 181.00", "money whole amount");
        checkEquals(Format.money(1125), "Rs. 1,125.00", "money 1125 grouped");
        checkEquals(Format.money(2000), "Rs. 2,000.00", "money 2000 grouped");
        checkEquals(Format.money(123456789.5), "Rs. 12,34,56,789.50", "money Indian grouping");
        checkEquals(Format.money(-1234.5), "-Rs. 1,234.50", "money negative");
        checkEquals(Format.money(0), "Rs. 0.00", "money zero");

        checkEquals(Format.moneyWhole(2000), "Rs. 2,000", "moneyWhole grouped");
        checkEquals(Format.groupIndian(0), "0", "group Indian 0");
        checkEquals(Format.groupIndian(999), "999", "group Indian 999");
        checkEquals(Format.groupIndian(1000), "1,000", "group Indian 1,000");
        checkEquals(Format.groupIndian(100000), "1,00,000", "group Indian 1,00,000");
        checkEquals(Format.groupIndian(10000000), "1,00,00,000", "group Indian 1,00,00,000");
        checkEquals(Format.groupIndian(123456789), "12,34,56,789", "group Indian 12,34,56,789");

        checkEquals(Format.round2(2.675), 2.68, "round2 half up");
        checkEquals(Format.fixed(24.5, 1), "24.5", "fixed one decimal");
        checkEquals(Format.multiplier(3.0), "x3.00", "multiplier x3.00");
        checkEquals(Format.multiplier(1.0), "x1.00", "multiplier x1.00");
        checkEquals(Format.multiplier(2.5), "x2.50", "multiplier x2.50");
        checkEquals(Format.multiplier(1.875), "x1.875", "multiplier x1.875");
        checkEquals(Format.multiplier(2.2317), "x2.2317", "multiplier x2.2317");

        checkEquals(Format.padLeft("7", 3), "  7", "padLeft");
        checkEquals(Format.padRight("7", 3), "7  ", "padRight spaces");
        checkEquals(Format.truncate("abcdef", 5), "ab...", "truncate adds dots");
        checkEquals(Format.truncate("abc", 5), "abc", "truncate short text");
        checkEquals(Format.repeat('-', 4), "----", "repeat char");
    }

    // ---- 5. Model validation and enum parsing -------------------------------

    private static void testModelValidationAndEnums() {
        checkEquals(VehicleType.parse("tempo"), VehicleType.TEMPO_TRAVELLER, "parse tempo");
        checkEquals(VehicleType.parse("Tempo Traveller"), VehicleType.TEMPO_TRAVELLER, "parse Tempo Traveller");
        checkEquals(VehicleType.parse("SUV"), VehicleType.SUV, "parse SUV");
        checkThrows(IllegalArgumentException.class, () -> VehicleType.parse("hovercraft"), "parse unknown vehicle");

        checkEquals(WeatherCondition.parse("heavy rain"), WeatherCondition.HEAVY_RAIN, "parse heavy rain");
        checkEquals(WeatherCondition.parse("HEAVY_RAIN"), WeatherCondition.HEAVY_RAIN, "parse HEAVY_RAIN");
        checkEquals(WeatherCondition.parse("clear"), WeatherCondition.CLEAR, "parse clear");
        checkThrows(IllegalArgumentException.class, () -> WeatherCondition.parse("snow"), "parse unknown weather");

        checkThrows(IllegalArgumentException.class, () -> new RideInput(" ", "P", "D", 5, 600, WeatherCondition.CLEAR, 0), "blank rider");
        checkThrows(IllegalArgumentException.class, () -> new RideInput("A", " ", "D", 5, 600, WeatherCondition.CLEAR, 0), "blank pickup");
        checkThrows(IllegalArgumentException.class, () -> new RideInput("A", "P", "", 5, 600, WeatherCondition.CLEAR, 0), "blank drop");
        checkThrows(IllegalArgumentException.class, () -> new RideInput("A", "P", "D", 0, 600, WeatherCondition.CLEAR, 0), "zero distance");
        checkThrows(IllegalArgumentException.class, () -> new RideInput("A", "P", "D", Double.NaN, 600, WeatherCondition.CLEAR, 0), "NaN distance");
        checkThrows(IllegalArgumentException.class, () -> new RideInput("A", "P", "D", Double.POSITIVE_INFINITY, 600, WeatherCondition.CLEAR, 0), "infinite distance");
        checkThrows(IllegalArgumentException.class, () -> new RideInput("A", "P", "D", 501, 600, WeatherCondition.CLEAR, 0), "distance above max");
        checkThrows(IllegalArgumentException.class, () -> new RideInput("A", "P", "D", 5, 1440, WeatherCondition.CLEAR, 0), "pickup at 24:00");
        checkThrows(IllegalArgumentException.class, () -> new RideInput("A", "P", "D", 5, 600, null, 0), "null weather");
        checkThrows(IllegalArgumentException.class, () -> new RideInput("A", "P", "D", 5, 600, WeatherCondition.CLEAR, -1), "negative flight delay");
        checkThrows(IllegalArgumentException.class, () -> new RideInput("A", "P", "D", 5, 600, WeatherCondition.CLEAR, 601), "flight delay above max");

        RideInput normalised = new RideInput("  Aarav   Mehta ", "  Airport   T2 ", " MG  Road ", 5, 600, WeatherCondition.CLEAR, 0);
        checkEquals(normalised.riderName(), "Aarav Mehta", "rider name normalised");
        checkEquals(normalised.pickupLocation(), "Airport T2", "pickup normalised");
        checkEquals(normalised.dropLocation(), "MG Road", "drop normalised");
    }

    // ---- 6. Pricing factors -------------------------------------------------

    private static RideInput neutralRide(double distanceKm, int pickupMinute, WeatherCondition weather, int delay) {
        return new RideInput("Test Rider", "Pickup", "Drop", distanceKm, pickupMinute, weather, delay);
    }

    private static FareBreakdown quote(RideInput input, int availableDrivers, int activeRequests) {
        return ENGINE.calculate(input, new DemandSnapshot(availableDrivers, activeRequests));
    }

    private static void assertFactor(double actual, double expected, String description) {
        checkNear(actual, expected, 1e-9, description);
    }

    private static void testDistanceBands() {
        // 11:00 is off-peak, clear weather, no delay, ratio 4.0 -> only distance and base fare vary.
        assertFactor(quote(neutralRide(0.5, 11 * 60, WeatherCondition.CLEAR, 0), 4, 1).factor("Distance").multiplier(), 1.00, "distance 0.5 km band");
        assertFactor(quote(neutralRide(5.0, 11 * 60, WeatherCondition.CLEAR, 0), 4, 1).factor("Distance").multiplier(), 1.00, "distance 5 km boundary stays band 1");
        assertFactor(quote(neutralRide(5.01, 11 * 60, WeatherCondition.CLEAR, 0), 4, 1).factor("Distance").multiplier(), 1.08, "distance 5.01 km band 2");
        assertFactor(quote(neutralRide(15.0, 11 * 60, WeatherCondition.CLEAR, 0), 4, 1).factor("Distance").multiplier(), 1.08, "distance 15 km boundary stays band 2");
        assertFactor(quote(neutralRide(15.01, 11 * 60, WeatherCondition.CLEAR, 0), 4, 1).factor("Distance").multiplier(), 1.15, "distance 15.01 km band 3");
        assertFactor(quote(neutralRide(30.0, 11 * 60, WeatherCondition.CLEAR, 0), 4, 1).factor("Distance").multiplier(), 1.15, "distance 30 km boundary stays band 3");
        assertFactor(quote(neutralRide(30.01, 11 * 60, WeatherCondition.CLEAR, 0), 4, 1).factor("Distance").multiplier(), 1.25, "distance 30.01 km band 4");
        assertFactor(quote(neutralRide(45.0, 11 * 60, WeatherCondition.CLEAR, 0), 4, 1).factor("Distance").multiplier(), 1.25, "distance 45 km band 4");
    }

    private static void testTimeOfDayBands() {
        assertFactor(timeMultiplier(6 * 60 + 59), 1.00, "06:59 off-peak");
        assertFactor(timeMultiplier(7 * 60), 1.25, "07:00 morning peak starts");
        assertFactor(timeMultiplier(9 * 60 + 59), 1.25, "09:59 still morning peak");
        assertFactor(timeMultiplier(10 * 60), 1.00, "10:00 morning peak ends");
        assertFactor(timeMultiplier(16 * 60 + 59), 1.00, "16:59 off-peak");
        assertFactor(timeMultiplier(17 * 60), 1.25, "17:00 evening peak starts");
        assertFactor(timeMultiplier(20 * 60 + 59), 1.25, "20:59 still evening peak");
        assertFactor(timeMultiplier(21 * 60), 1.00, "21:00 evening peak ends");
        assertFactor(timeMultiplier(22 * 60), 1.20, "22:00 late night starts");
        assertFactor(timeMultiplier(23 * 60 + 59), 1.20, "23:59 late night");
        assertFactor(timeMultiplier(0), 1.20, "00:00 late night wraps past midnight");
        assertFactor(timeMultiplier(4 * 60 + 59), 1.20, "04:59 late night ends");
        assertFactor(timeMultiplier(5 * 60), 1.00, "05:00 off-peak again");
    }

    private static double timeMultiplier(int minute) {
        return quote(neutralRide(4.0, minute, WeatherCondition.CLEAR, 0), 4, 1).factor("Time of day").multiplier();
    }

    private static void testWeatherAndFlightDelayBands() {
        assertFactor(quote(neutralRide(4.0, 11 * 60, WeatherCondition.CLEAR, 0), 4, 1).factor("Weather").multiplier(), 1.00, "weather clear");
        assertFactor(quote(neutralRide(4.0, 11 * 60, WeatherCondition.RAIN, 0), 4, 1).factor("Weather").multiplier(), 1.20, "weather rain");
        assertFactor(quote(neutralRide(4.0, 11 * 60, WeatherCondition.HEAVY_RAIN, 0), 4, 1).factor("Weather").multiplier(), 1.35, "weather heavy rain");
        assertFactor(quote(neutralRide(4.0, 11 * 60, WeatherCondition.STORM, 0), 4, 1).factor("Weather").multiplier(), 1.50, "weather storm");

        assertFactor(delayMultiplier(0), 1.00, "delay 0");
        assertFactor(delayMultiplier(1), 1.08, "delay 1");
        assertFactor(delayMultiplier(30), 1.08, "delay 30 boundary");
        assertFactor(delayMultiplier(31), 1.15, "delay 31");
        assertFactor(delayMultiplier(60), 1.15, "delay 60 boundary");
        assertFactor(delayMultiplier(61), 1.20, "delay 61");
        assertFactor(delayMultiplier(600), 1.20, "delay 600");
    }

    private static double delayMultiplier(int delayMinutes) {
        return quote(neutralRide(4.0, 11 * 60, WeatherCondition.CLEAR, delayMinutes), 4, 1)
                .factor("Flight delay").multiplier();
    }

    private static void testDemandRatioBands() {
        checkNear(new DemandSnapshot(4, 2).ratio(), 2.0, 1e-9, "demand ratio 2.0");
        checkNear(new DemandSnapshot(1, 4).ratio(), 0.25, 1e-9, "demand ratio 0.25");
        assertFactor(demandMultiplier(4, 2), 1.00, "ratio 2.00 abundant");
        assertFactor(demandMultiplier(199, 100), 1.10, "ratio 1.99 balanced");
        assertFactor(demandMultiplier(2, 2), 1.10, "ratio 1.00 balanced boundary");
        assertFactor(demandMultiplier(99, 100), 1.30, "ratio 0.99 high");
        assertFactor(demandMultiplier(1, 2), 1.30, "ratio 0.50 high boundary");
        assertFactor(demandMultiplier(49, 100), 1.55, "ratio 0.49 tight");
        assertFactor(demandMultiplier(1, 4), 1.55, "ratio 0.25 tight boundary");
        assertFactor(demandMultiplier(24, 100), 1.85, "ratio 0.24 critical");
        assertFactor(demandMultiplier(0, 1), 1.85, "ratio 0.00 critical");
        checkThrows(IllegalArgumentException.class, () -> new DemandSnapshot(-1, 1), "negative available drivers");
        checkThrows(IllegalArgumentException.class, () -> new DemandSnapshot(1, 0), "zero active requests");
    }

    private static double demandMultiplier(int available, int active) {
        return quote(neutralRide(4.0, 11 * 60, WeatherCondition.CLEAR, 0), available, active)
                .factor("Demand").multiplier();
    }

    // ---- 7. Full pipeline and caps -----------------------------------------

    private static void testFarePipelineAndCaps() {
        FareBreakdown flat = quote(neutralRide(4.0, 11 * 60, WeatherCondition.CLEAR, 0), 4, 1);
        checkEquals(flat.getBaseCharge(), 40.0, "flag-fall charge");
        checkEquals(flat.getDistanceCharge(), 52.0, "distance charge 4 km");
        checkEquals(flat.getTravelMinutes(), 8, "travel minutes 4 km");
        checkEquals(flat.getTimeCharge(), 12.0, "time charge 8 min");
        checkEquals(flat.getBaseFare(), 104.0, "base fare 4 km");
        checkEquals(flat.getFactors().size(), 5, "five surge factors");
        checkEquals(flat.getRawSurgeMultiplier(), 1.0, "neutral raw multiplier");
        checkEquals(flat.getAppliedSurgeMultiplier(), 1.0, "neutral applied multiplier");
        check(!flat.isMultiplierCapApplied(), "neutral multiplier not capped");
        check(!flat.isFareCapApplied(), "neutral fare not capped");
        checkEquals(flat.getFinalFare(), 104L, "neutral final fare");

        // R1 from the demo: 8 km, 06:15, clear, no delay, demand ratio 4.0.
        FareBreakdown r1 = quote(neutralRide(8.0, 6 * 60 + 15, WeatherCondition.CLEAR, 0), 4, 1);
        checkEquals(r1.getBaseFare(), 168.0, "R1 base fare");
        checkEquals(r1.getRawSurgeMultiplier(), 1.08, "R1 raw multiplier");
        checkEquals(r1.getFinalFare(), 181L, "R1 final fare 181.44 rounded to 181");

        // R2 from the demo: 35 km, 08:00, rain, no delay, demand ratio 4.0.
        FareBreakdown r2 = quote(neutralRide(35.0, 8 * 60, WeatherCondition.RAIN, 0), 4, 1);
        checkEquals(r2.getBaseFare(), 600.0, "R2 base fare");
        checkEquals(r2.getRawSurgeMultiplier(), 1.875, "R2 raw multiplier");
        checkEquals(r2.getAppliedSurgeMultiplier(), 1.875, "R2 applied multiplier");
        checkEquals(r2.getFinalFare(), 1125L, "R2 final fare");
        check(!r2.isMultiplierCapApplied() && !r2.isFareCapApplied(), "R2 has no cap");

        // R3 from the demo: 24.5 km, 18:30, heavy rain, 45 min delay, demand ratio 4.0.
        FareBreakdown r3 = quote(neutralRide(24.5, 18 * 60 + 30, WeatherCondition.HEAVY_RAIN, 45), 4, 1);
        checkEquals(r3.getBaseFare(), 432.0, "R3 base fare");
        checkEquals(r3.getRawSurgeMultiplier(), 2.2317, "R3 raw multiplier");
        checkEquals(r3.getSurgedFare(), 964.0944, "R3 surged fare");
        checkEquals(r3.getFinalFare(), 964L, "R3 final fare");
        check(!r3.isMultiplierCapApplied() && !r3.isFareCapApplied(), "R3 has no cap");

        // R5 from the demo: 42 km, 18:50, storm, 90 min delay, demand 2 free / 3 active.
        FareBreakdown r5 = quote(neutralRide(42.0, 18 * 60 + 50, WeatherCondition.STORM, 90), 2, 3);
        checkEquals(r5.getBaseFare(), 712.0, "R5 base fare");
        checkEquals(r5.getRawSurgeMultiplier(), 3.6563, "R5 raw multiplier");
        check(r5.isMultiplierCapApplied(), "R5 multiplier cap applied");
        checkEquals(r5.getAppliedSurgeMultiplier(), 3.0, "R5 applied multiplier clamped to 3.0");
        checkEquals(r5.getSurgedFare(), 2136.0, "R5 surged fare before fare cap");
        check(r5.isFareCapApplied(), "R5 fare cap applied");
        checkEquals(r5.getFareCap(), PricingPolicy.MAX_FARE_CAP, "R5 fare cap value");
        checkEquals(r5.getFinalFare(), 2000L, "R5 final fare capped at 2000");
        checkEquals(r5.getFareCapSavings(), 136L, "R5 fare-cap saving");
        checkEquals(r5.factor("Distance").multiplier(), 1.25, "R5 distance factor");
        checkEquals(r5.factor("Time of day").multiplier(), 1.25, "R5 time factor");
        checkEquals(r5.factor("Weather").multiplier(), 1.50, "R5 weather factor");
        checkEquals(r5.factor("Flight delay").multiplier(), 1.20, "R5 flight delay factor");
        checkEquals(r5.factor("Demand").multiplier(), 1.30, "R5 demand factor");
        check(r5.factor("Demand").detail().contains("ratio 0.67"), "R5 demand detail shows ratio");

        // Multiplier cap only (fare stays under the rupee cap): 0 free drivers, 35 km, 18:30, storm, 45 min delay.
        FareBreakdown multiplierOnly = quote(neutralRide(35.0, 18 * 60 + 30, WeatherCondition.STORM, 45), 0, 1);
        checkEquals(multiplierOnly.getRawSurgeMultiplier(), 4.9863, "multiplier-only case raw multiplier");
        check(multiplierOnly.isMultiplierCapApplied(), "multiplier-only case cap applied");
        checkEquals(multiplierOnly.getAppliedSurgeMultiplier(), 3.0, "multiplier-only applied multiplier");
        checkEquals(multiplierOnly.getBaseFare(), 600.0, "multiplier-only base fare");
        checkEquals(multiplierOnly.getSurgedFare(), 1800.0, "multiplier-only surged fare");
        check(!multiplierOnly.isFareCapApplied(), "multiplier-only fare cap not reached");
        checkEquals(multiplierOnly.getFinalFare(), 1800L, "multiplier-only final fare");
        checkEquals(multiplierOnly.getFareCapSavings(), 0L, "multiplier-only saving zero");

        checkThrows(IllegalArgumentException.class, () -> r5.factor("Unknown"), "unknown factor name");
        checkEquals(r5.factor("weather").multiplier(), 1.5, "factor lookup is case-insensitive");
    }

    private static void testFareCapNeverExceeded() {
        WeatherCondition[] weathers = WeatherCondition.values();
        boolean sawMultiplierCap = false;
        boolean sawFareCap = false;
        for (int kmIndex = 1; kmIndex <= 60; kmIndex++) {
            double km = kmIndex * 7.5; // 7.5 km to 450 km
            for (int minute = 0; minute < 24 * 60; minute += 137) {
                for (WeatherCondition weather : weathers) {
                    for (int available = 0; available <= 3; available += 3) {
                        FareBreakdown fare = quote(neutralRide(km, minute, weather, (minute % 90)), available, 1 + (minute % 4));
                        if (fare.getAppliedSurgeMultiplier() > PricingPolicy.MAX_SURGE_MULTIPLIER + 1e-9) {
                            check(false, "applied multiplier exceeded cap for km=" + km + " minute=" + minute);
                        }
                        if (fare.getFinalFare() > Math.round(PricingPolicy.MAX_FARE_CAP)) {
                            check(false, "final fare exceeded cap for km=" + km + " minute=" + minute);
                        }
                        if (fare.getFinalFare() <= 0) {
                            check(false, "final fare must be positive");
                        }
                        sawMultiplierCap |= fare.isMultiplierCapApplied();
                        sawFareCap |= fare.isFareCapApplied();
                    }
                }
            }
        }
        check(sawMultiplierCap, "sweep exercised multiplier cap");
        check(sawFareCap, "sweep exercised fare cap");
    }

    // ---- 8. Dispatcher ------------------------------------------------------

    private static void testDriverRegistrationValidation() {
        RideDispatchService service = new RideDispatchService();
        checkThrows(IllegalArgumentException.class, () -> service.addDriver(" ", "KA 01", VehicleType.SEDAN, DriverStatus.ON_DUTY), "blank driver name");
        checkThrows(IllegalArgumentException.class, () -> service.addDriver("A", " ", VehicleType.SEDAN, DriverStatus.ON_DUTY), "blank vehicle number");
        checkThrows(IllegalArgumentException.class, () -> service.addDriver("A", "KA 01", null, DriverStatus.ON_DUTY), "null vehicle type");
        checkThrows(IllegalArgumentException.class, () -> service.addDriver("A", "KA 01", VehicleType.SEDAN, null), "null driver status");
        checkEquals(service.getDrivers().size(), 0, "failed registrations do not create drivers");

        Driver d1 = service.addDriver("  Ramesh   Kumar ", "  ka 01 ab 1234 ", VehicleType.SEDAN, DriverStatus.ON_DUTY);
        checkEquals(d1.getId(), "D1", "first driver ID");
        checkEquals(d1.getName(), "Ramesh Kumar", "driver name normalised");
        checkEquals(d1.getVehicleNumber(), "KA 01 AB 1234", "vehicle number normalised to upper case");
        Driver d2 = service.addDriver("Suresh", "KA 02", VehicleType.SUV, DriverStatus.OFF_DUTY);
        checkEquals(d2.getId(), "D2", "second driver ID");
        checkEquals(service.getDriver(" d1 ").getName(), "Ramesh Kumar", "driver lookup is trimmed and case-insensitive");
        check(service.findDriver("D9").isEmpty(), "unknown driver lookup empty");
        check(service.findDriver("").isEmpty(), "blank driver lookup empty");
        check(service.findRide("").isEmpty(), "blank ride lookup empty");
        checkThrows(IllegalArgumentException.class, () -> service.getDriver("D9"), "unknown driver lookup");
        checkThrows(IllegalArgumentException.class, () -> service.getRide("R1"), "unknown ride lookup");
        checkThrows(IllegalArgumentException.class, () -> service.setDriverStatus("D1", null), "null duty status update");
        checkEquals(service.onDutyDriverCount(), 1L, "on-duty driver count");
    }

    private static void testAllocationConflictAndDemand() {
        RideDispatchService service = new RideDispatchService();
        service.addDriver("Ramesh", "KA 01", VehicleType.SEDAN, DriverStatus.ON_DUTY); // D1
        service.addDriver("Suresh", "KA 02", VehicleType.SUV, DriverStatus.OFF_DUTY);   // D2

        RideRequest r1 = service.requestRide(neutralRide(5.0, 9 * 60, WeatherCondition.CLEAR, 0));
        checkEquals(r1.getId(), "R1", "first ride ID");
        checkEquals(r1.getSlot().describe(), "09:00-09:20", "R1 slot is 20 minutes");
        checkEquals(r1.getStatus(), RideStatus.ASSIGNED, "R1 assigned");
        checkEquals(r1.getAssignedDriverId(), "D1", "R1 assigned to D1");
        checkEquals(r1.getDemand().availableDrivers(), 1, "R1 demand sees one free driver");
        checkEquals(r1.getDemand().activeRequests(), 1, "R1 demand counts itself");
        assertFactor(r1.getFare().factor("Demand").multiplier(), 1.10, "R1 demand ratio 1.0 -> 1.10");
        assertFactor(r1.getFare().factor("Time of day").multiplier(), 1.25, "R1 09:00 is morning peak");
        checkEquals(r1.getFare().getBaseFare(), 120.0, "R1 base fare 5 km");
        checkEquals(r1.getFare().getFinalFare(), 165L, "R1 final fare 120 x 1.25 x 1.10 = 165");
        check(r1.getAllocationNote().contains("only free on-duty driver"), "R1 note mentions only free driver");

        RideRequest r2 = service.requestRide(neutralRide(5.0, 9 * 60 + 10, WeatherCondition.CLEAR, 0));
        checkEquals(r2.getSlot().describe(), "09:10-09:30", "R2 slot overlaps R1");
        checkEquals(r2.getStatus(), RideStatus.REJECTED, "R2 rejected: D1 busy, D2 off duty");
        checkEquals(r2.getAssignedDriverId(), null, "rejected ride has no driver");
        check(r2.getRejectionReason().contains("No on-duty driver"), "R2 rejection reason");
        checkEquals(r2.getDemand().availableDrivers(), 0, "R2 sees zero free drivers");
        checkEquals(r2.getDemand().activeRequests(), 2, "R2 demand counts R1 and itself");
        assertFactor(r2.getFare().factor("Demand").multiplier(), 1.85, "R2 ratio 0.0 -> 1.85");
        checkEquals(service.activeRidesForDriver(service.getDriver("D1")).size(), 1, "D1 still holds only R1");
        checkEquals(service.activeRideCount(), 1L, "only one active ride");

        service.setDriverStatus("d2", DriverStatus.ON_DUTY);
        RideRequest r4 = service.requestRide(neutralRide(5.0, 9 * 60 + 20, WeatherCondition.CLEAR, 0));
        checkEquals(r4.getSlot().describe(), "09:20-09:40", "R4 starts exactly when R1 ends");
        checkEquals(r4.getStatus(), RideStatus.ASSIGNED, "R4 assigned across a touching boundary");
        checkEquals(r4.getAssignedDriverId(), "D2", "R4 goes to the less-loaded D2");
        checkEquals(r4.getDemand().availableDrivers(), 2, "R4 sees D1 and D2 free (touching is allowed)");
        checkEquals(r4.getDemand().activeRequests(), 1, "R4 has no overlapping active rides");
        assertFactor(r4.getFare().factor("Demand").multiplier(), 1.00, "R4 ratio 2.0 -> 1.00");

        RideRequest r5 = service.requestRide(neutralRide(5.0, 9 * 60 + 25, WeatherCondition.CLEAR, 0));
        checkEquals(r5.getStatus(), RideStatus.ASSIGNED, "R5 assigned to D1 after R1 ended");
        checkEquals(r5.getAssignedDriverId(), "D1", "R5 goes to D1");
        checkEquals(r5.getDemand().availableDrivers(), 1, "R5 sees only D1 free");
        checkEquals(r5.getDemand().activeRequests(), 2, "R5 overlaps only R4");
        assertFactor(r5.getFare().factor("Demand").multiplier(), 1.30, "R5 ratio 0.5 -> 1.30");
        check(r5.getAllocationNote().contains("only free on-duty driver for 09:25-09:45"), "R5 note names the only free driver and slot");
    }

    private static void testLeastLoadedDriverSelection() {
        RideDispatchService service = new RideDispatchService();
        service.addDriver("A", "KA 01", VehicleType.SEDAN, DriverStatus.ON_DUTY); // D1
        service.addDriver("B", "KA 02", VehicleType.SEDAN, DriverStatus.ON_DUTY); // D2
        service.addDriver("C", "KA 03", VehicleType.SEDAN, DriverStatus.ON_DUTY); // D3

        checkEquals(service.requestRide(neutralRide(5.0, 9 * 60, WeatherCondition.CLEAR, 0)).getAssignedDriverId(), "D1", "first ride to D1");
        checkEquals(service.requestRide(neutralRide(5.0, 11 * 60, WeatherCondition.CLEAR, 0)).getAssignedDriverId(), "D2", "second ride to D2");
        checkEquals(service.requestRide(neutralRide(5.0, 13 * 60, WeatherCondition.CLEAR, 0)).getAssignedDriverId(), "D3", "third ride to D3");
        checkEquals(service.requestRide(neutralRide(5.0, 15 * 60, WeatherCondition.CLEAR, 0)).getAssignedDriverId(), "D1", "all loads 1 -> registration order picks D1");
        checkEquals(service.requestRide(neutralRide(5.0, 7 * 60, WeatherCondition.CLEAR, 0)).getAssignedDriverId(), "D2", "D1 has 2 rides -> D2 picked (D2 before D3)");

        // Tie on ride count is broken by fewer scheduled minutes.
        RideDispatchService minutes = new RideDispatchService();
        minutes.addDriver("Long", "KA 01", VehicleType.SEDAN, DriverStatus.ON_DUTY);  // D1
        minutes.addDriver("Short", "KA 02", VehicleType.SEDAN, DriverStatus.ON_DUTY); // D2
        checkEquals(minutes.requestRide(neutralRide(30.0, 9 * 60, WeatherCondition.CLEAR, 0)).getAssignedDriverId(), "D1", "long ride goes to D1");
        checkEquals(minutes.requestRide(neutralRide(5.0, 9 * 60, WeatherCondition.CLEAR, 0)).getAssignedDriverId(), "D2", "overlapping short ride goes to D2");
        checkEquals(minutes.scheduledMinutesForDriver(minutes.getDriver("D1")), 70L, "D1 holds 70 scheduled minutes");
        checkEquals(minutes.scheduledMinutesForDriver(minutes.getDriver("D2")), 20L, "D2 holds 20 scheduled minutes");
        checkEquals(minutes.requestRide(neutralRide(5.0, 12 * 60, WeatherCondition.CLEAR, 0)).getAssignedDriverId(), "D2", "both have 1 ride; D2 has fewer minutes");
    }

    private static void testSlotBoundariesAndCancellation() {
        RideDispatchService service = new RideDispatchService();
        service.addDriver("Only", "KA 01", VehicleType.SEDAN, DriverStatus.ON_DUTY);

        RideRequest r1 = service.requestRide(neutralRide(10.0, 10 * 60, WeatherCondition.CLEAR, 0));
        checkEquals(r1.getSlot().describe(), "10:00-10:30", "10 km ride gets 30-minute slot (20 min travel + 10 buffer)");
        checkEquals(r1.getStatus(), RideStatus.ASSIGNED, "R1 assigned");
        RideRequest r2 = service.requestRide(neutralRide(10.0, 10 * 60 + 29, WeatherCondition.CLEAR, 0));
        checkEquals(r2.getStatus(), RideStatus.REJECTED, "R2 one minute before R1 ends is rejected");
        RideRequest r3 = service.requestRide(neutralRide(10.0, 10 * 60 + 30, WeatherCondition.CLEAR, 0));
        checkEquals(r3.getSlot().describe(), "10:30-11:00", "R3 slot touches R1");
        checkEquals(r3.getStatus(), RideStatus.ASSIGNED, "R3 starting at R1's end is assigned");
        checkEquals(r3.getAssignedDriverId(), "D1", "R3 same driver back-to-back");
        checkEquals(service.activeRidesForDriver(service.getDriver("D1")).size(), 2, "driver holds both back-to-back rides");

        RideRequest r4 = service.requestRide(neutralRide(5.0, 10 * 60 + 15, WeatherCondition.CLEAR, 0));
        checkEquals(r4.getSlot().describe(), "10:15-10:35", "R4 slot straddles both rides");
        checkEquals(r4.getStatus(), RideStatus.REJECTED, "R4 rejected because it overlaps both R1 and R3");
        checkEquals(r4.getDemand().availableDrivers(), 0, "R4 no free driver");
        checkEquals(r4.getDemand().activeRequests(), 3, "R4 overlaps two active rides plus itself");

        RideDispatchService cancel = new RideDispatchService();
        cancel.addDriver("Only", "KA 01", VehicleType.SEDAN, DriverStatus.ON_DUTY);
        RideRequest a = cancel.requestRide(neutralRide(10.0, 10 * 60, WeatherCondition.CLEAR, 0));
        RideRequest b = cancel.requestRide(neutralRide(5.0, 10 * 60 + 10, WeatherCondition.CLEAR, 0));
        checkEquals(a.getStatus(), RideStatus.ASSIGNED, "cancellation setup: R1 assigned");
        checkEquals(b.getStatus(), RideStatus.REJECTED, "cancellation setup: R2 rejected");
        checkThrows(IllegalStateException.class, () -> cancel.cancelRide("R2"), "cannot cancel a rejected ride");

        RideRequest cancelled = cancel.cancelRide(" r1 ");
        checkEquals(cancelled.getStatus(), RideStatus.CANCELLED, "R1 cancelled via case-insensitive ID");
        checkEquals(cancel.activeRidesForDriver(cancel.getDriver("D1")).size(), 0, "cancelled ride no longer occupies driver");
        checkEquals(cancel.scheduledMinutesForDriver(cancel.getDriver("D1")), 0L, "cancelled ride releases scheduled minutes");
        checkEquals(cancel.activeRideCount(), 0L, "no active rides after cancellation");
        checkThrows(IllegalStateException.class, () -> cancel.cancelRide("R1"), "cannot cancel twice");

        RideRequest d = cancel.requestRide(neutralRide(5.0, 10 * 60 + 10, WeatherCondition.CLEAR, 0));
        checkEquals(d.getStatus(), RideStatus.ASSIGNED, "freed slot can be booked again");
        checkEquals(d.getAssignedDriverId(), "D1", "same driver re-used after cancellation");
        checkEquals(d.getId(), "R3", "ride IDs keep increasing");
        d.cancel();
        checkEquals(d.getStatus(), RideStatus.CANCELLED, "RideRequest.cancel changes status");
        checkThrows(IllegalStateException.class, d::cancel, "RideRequest.cancel twice throws");
        checkThrows(IllegalArgumentException.class, () -> cancel.cancelRide("R99"), "cancelling unknown ride");
        checkThrows(IllegalArgumentException.class, () -> cancel.requestRide(null), "null ride input rejected");
    }

    private static void testDriverDutyStatus() {
        RideDispatchService service = new RideDispatchService();
        service.addDriver("Only", "KA 01", VehicleType.SEDAN, DriverStatus.ON_DUTY);
        RideRequest r1 = service.requestRide(neutralRide(5.0, 9 * 60, WeatherCondition.CLEAR, 0));
        checkEquals(r1.getStatus(), RideStatus.ASSIGNED, "duty setup: R1 assigned");

        Driver updated = service.setDriverStatus("D1", DriverStatus.OFF_DUTY);
        checkEquals(updated.getStatus(), DriverStatus.OFF_DUTY, "driver switched off duty");
        checkEquals(service.onDutyDriverCount(), 0L, "no on-duty drivers");
        checkEquals(service.activeRidesForDriver(updated).size(), 1, "existing ride kept while off duty");

        RideRequest r2 = service.requestRide(neutralRide(5.0, 12 * 60, WeatherCondition.CLEAR, 0));
        checkEquals(r2.getStatus(), RideStatus.REJECTED, "off-duty driver gets no new ride");
        checkEquals(r2.getDemand().availableDrivers(), 0, "off-duty driver not counted as available");
        checkEquals(r2.getDemand().activeRequests(), 1, "non-overlapping existing ride not counted as active for this slot");

        service.setDriverStatus("D1", DriverStatus.ON_DUTY);
        RideRequest r3 = service.requestRide(neutralRide(5.0, 12 * 60, WeatherCondition.CLEAR, 0));
        checkEquals(r3.getStatus(), RideStatus.ASSIGNED, "driver back on duty receives ride");
        checkEquals(r3.getAssignedDriverId(), "D1", "R3 assigned to D1");
        checkEquals(service.activeRidesForDriver(service.getDriver("D1")).size(), 2, "driver now holds two non-overlapping rides");
        checkEquals(service.scheduledMinutesForDriver(service.getDriver("D1")), 40L, "two 20-minute rides scheduled");
        checkEquals(service.activeRideCount(), 2L, "two active rides");
    }

    // ---- 9. Demo and console ------------------------------------------------

    private static void testDemoScenario() {
        StringWriter buffer = new StringWriter();
        PrintWriter writer = new PrintWriter(buffer);
        DemoScenario.run(writer);
        writer.flush();
        String output = buffer.toString();

        checkContains(output, "BUILT-IN DEMO SCENARIO", "demo title");
        checkContains(output, "DEMO SUMMARY - 8 requests: 6 assigned (active), 1 rejected, 1 cancelled", "demo summary counts");
        checkContains(output, row("Raw surge multiplier (product of all five factors)", "x3.6563"), "demo shows raw multiplier x3.6563");
        checkContains(output, row("Raw surge multiplier (product of all five factors)", "x3.1913"), "demo shows rejected ride raw multiplier x3.1913");
        checkContains(output, "CAP APPLIED: raw multiplier exceeds the multiplier cap", "demo shows multiplier cap applied");
        checkContains(output, "CAP APPLIED: surged fare exceeds the maximum fare cap", "demo shows fare cap applied");
        checkContains(output, row("FINAL RIDE PRICE", "Rs. 2,000.00"), "demo shows capped final price");
        checkContains(output, row("FINAL QUOTED PRICE (not charged - request rejected)", "Rs. 984.00"), "demo shows rejected ride quoted price");
        checkContains(output, "Outcome : REJECTED - no driver allocated, slot left unassigned", "demo shows rejection");
        checkContains(output, "Outcome : ASSIGNED to D2 Suresh Patil (SUV, KA 01 CD 5678)", "demo shows D2 reuse after cancellation");
        checkContains(output, "R6 status is now CANCELLED. R7 stays REJECTED - rejected requests are not queued.", "demo explains cancellation");
    }

    private static void testConsoleManualFlow() {
        String input = String.join("\n",
                "1", "Ramesh Kumar", "KA 01 AB 1234", "sedan", "on",
                "1", "Suresh Patil", "KA 01 CD 5678", "suv", "off",
                "3", "Aarav Mehta", "Kempegowda Airport T2", "Electronic City", "24.5", "18:30", "heavy_rain", "45",
                "4",
                "5", "R1",
                "6", "D1",
                "7", "R1",
                "4",
                "9",
                "0") + "\n";
        StringWriter buffer = new StringWriter();
        PrintWriter writer = new PrintWriter(buffer, true);
        ConsoleApp app = new ConsoleApp(new StringReader(input), writer, new RideDispatchService());
        app.run();
        writer.flush();
        String output = buffer.toString();

        checkContains(output, "SURGE PRICING & SLOT ALLOCATION ENGINE", "console banner");
        checkContains(output, "Added D1 Ramesh Kumar (Sedan, KA 01 AB 1234) - ON DUTY.", "console adds driver D1");
        checkContains(output, "Added D2 Suresh Patil (SUV, KA 01 CD 5678) - OFF DUTY.", "console adds off-duty driver D2");
        checkContains(output, "Drivers: 2 (1 on duty) | Ride requests: 0 (0 active)", "console status summary before ride");
        checkContains(output, "Drivers: 2 (1 on duty) | Ride requests: 1 (1 active)", "console status summary after ride");
        checkContains(output, "PRICING EXPLANATION - Ride R1 | Aarav Mehta", "console prints ride pricing header");
        checkContains(output, "24.5 km (15-30 km, long trip)", "console shows distance factor");
        checkContains(output, "18:30 evening peak (17:00-21:00)", "console shows time factor");
        checkContains(output, "Heavy rain", "console shows weather factor");
        checkContains(output, "45 min delay (31-60 min band)", "console shows flight delay factor");
        checkContains(output, row("Raw surge multiplier (product of all five factors)", "x2.4549"), "console shows raw multiplier");
        checkContains(output, "1 on-duty free / 1 active (ratio 1.00)", "console shows demand snapshot");
        checkContains(output, row("FINAL RIDE PRICE", "Rs. 1,061.00"), "console shows final price");
        checkContains(output, "Outcome : ASSIGNED to D1 Ramesh Kumar (Sedan, KA 01 AB 1234)", "console shows assignment");
        checkContains(output, "only free on-duty driver for 18:30-19:29", "console shows why this driver was chosen");
        checkContains(output, "Driver  : D1 Ramesh Kumar (Sedan, KA 01 AB 1234)", "schedule flow prints driver header");
        checkContains(output, "1 assigned ride(s), 59 scheduled minute(s)", "schedule flow shows load");
        checkContains(output, "Ride R1 cancelled. D1 Ramesh Kumar (Sedan, KA 01 AB 1234) is free again for slot 18:30-19:29.", "cancel flow releases driver");
        checkContains(output, "Drivers: 2 (1 on duty) | Ride requests: 1 (0 active)", "console status summary after cancellation");
        checkContains(output, "PRICING RULES AND CAPS", "pricing rules option");
        checkContains(output, "Multiplier cap   = raw multiplier is clamped to a maximum of x3.00", "pricing rules mention multiplier cap");
        checkContains(output, "Fare cap         = final price is capped at Rs. 2,000 per ride", "pricing rules mention fare cap");
        checkContains(output, "Goodbye. Drive safe!", "console exits cleanly");
    }

    private static void testConsoleValidationAndEof() {
        // Invalid time aborts only that flow; the menu survives and option 0 still exits.
        String badTime = String.join("\n",
                "3", "Aarav", "Airport", "MG Road", "8", "25:00",
                "42",
                "1", "Ramesh", "KA 01", "hovercraft",
                "0") + "\n";
        StringWriter buffer = new StringWriter();
        PrintWriter writer = new PrintWriter(buffer, true);
        new ConsoleApp(new StringReader(badTime), writer, new RideDispatchService()).run();
        writer.flush();
        String output = buffer.toString();
        checkContains(output, "[!] Enter a valid 24-hour time between 00:00 and 23:59.", "invalid time message");
        checkContains(output, "[!] Invalid option \"42\". Enter a number from 0 to 9.", "invalid menu option message");
        checkContains(output, "[!] Unknown vehicle type \"hovercraft\". Use hatchback, sedan, suv or tempo.", "invalid vehicle type message");
        checkContains(output, "Goodbye. Drive safe!", "console still exits after invalid input");
        check(!output.contains("ASSIGNED to"), "no ride was assigned after invalid input");
        check(output.contains("Drivers: 0 (0 on duty) | Ride requests: 0 (0 active)"), "no driver was added after invalid type");

        // Immediate EOF at the menu is handled gracefully.
        StringWriter eofBuffer = new StringWriter();
        PrintWriter eofWriter = new PrintWriter(eofBuffer, true);
        new ConsoleApp(new StringReader(""), eofWriter, new RideDispatchService()).run();
        eofWriter.flush();
        checkContains(eofBuffer.toString(), "Input closed. Goodbye.", "EOF at menu handled");

        // EOF in the middle of a prompt is also handled gracefully.
        StringWriter midBuffer = new StringWriter();
        PrintWriter midWriter = new PrintWriter(midBuffer, true);
        new ConsoleApp(new StringReader("3\nAarav\nAirport\n"), midWriter, new RideDispatchService()).run();
        midWriter.flush();
        checkContains(midBuffer.toString(), "Input closed. Goodbye.", "EOF inside a flow handled");

        // Empty Enter on view-rides skips the detail and returns to the menu.
        String skipDetail = String.join("\n",
                "3", "Aarav Mehta", "Airport", "MG Road", "8", "11:00", "clear", "0",
                "5", "",
                "0") + "\n";
        StringWriter skipBuffer = new StringWriter();
        PrintWriter skipWriter = new PrintWriter(skipBuffer, true);
        new ConsoleApp(new StringReader(skipDetail), skipWriter, new RideDispatchService()).run();
        skipWriter.flush();
        String skipOutput = skipBuffer.toString();
        check(skipOutput.contains("PRICING EXPLANATION - Ride R1 | Aarav Mehta"), "booking prints pricing");
        checkCounting(skipOutput, "PRICING EXPLANATION - Ride R1", 1, "Enter on ride ID skips the second pricing print");
    }

    // ---- Assertion helpers --------------------------------------------------

    /** Mirrors ConsoleFormatter's fare-row layout so alignment can be asserted without counting spaces. */
    private static String row(String label, String value) {
        return "    " + Format.padRight(label, 60) + Format.padLeft(value, 22);
    }

    private static void check(boolean condition, String description) {
        checks++;
        if (!condition) {
            failures++;
            System.out.println("FAIL: " + description);
        }
    }

    private static void checkEquals(Object actual, Object expected, String description) {
        boolean same = Objects.equals(actual, expected);
        if (!same && actual instanceof Number && expected instanceof Number) {
            same = Math.abs(((Number) actual).doubleValue() - ((Number) expected).doubleValue()) < 1e-9;
        }
        check(same, description + " (expected " + expected + ", got " + actual + ")");
    }

    private static void checkNear(double actual, double expected, double tolerance, String description) {
        check(Math.abs(actual - expected) <= tolerance, description + " (expected " + expected + ", got " + actual + ")");
    }

    private static void checkContains(String haystack, String needle, String description) {
        check(haystack.contains(needle), description + " - missing text: " + needle);
    }

    private static void checkCounting(String haystack, String needle, int expected, String description) {
        int count = 0;
        int from = 0;
        while ((from = haystack.indexOf(needle, from)) >= 0) {
            count++;
            from += needle.length();
        }
        checkEquals(count, expected, description + " (occurrences of \"" + needle + "\")");
    }

    private static void checkThrows(Class<? extends RuntimeException> expectedType, Runnable action, String description) {
        checks++;
        try {
            action.run();
            failures++;
            System.out.println("FAIL: expected " + expectedType.getSimpleName() + " but nothing was thrown - " + description);
        } catch (RuntimeException ex) {
            if (!expectedType.isInstance(ex)) {
                failures++;
                System.out.println("FAIL: expected " + expectedType.getSimpleName() + " but got "
                        + ex.getClass().getSimpleName() + " (" + ex.getMessage() + ") - " + description);
            }
        }
    }
}
