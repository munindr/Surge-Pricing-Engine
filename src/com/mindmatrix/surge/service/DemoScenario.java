package com.mindmatrix.surge.service;

import com.mindmatrix.surge.model.DriverStatus;
import com.mindmatrix.surge.model.RideInput;
import com.mindmatrix.surge.model.RideRequest;
import com.mindmatrix.surge.model.RideStatus;
import com.mindmatrix.surge.model.VehicleType;
import com.mindmatrix.surge.model.WeatherCondition;
import com.mindmatrix.surge.ui.ConsoleFormatter;

import java.io.PrintWriter;
import java.util.List;

/**
 * Scripted, self-contained demonstration of the engine. It runs on its own
 * {@link RideDispatchService} instance so the user's interactive session is
 * never modified. The scenario is a rainy Friday evening at Bengaluru airport.
 */
public final class DemoScenario {

    private DemoScenario() {
    }

    public static void run(PrintWriter out) {
        RideDispatchService service = new RideDispatchService();

        out.println();
        out.println("  " + "=".repeat(88));
        out.println("  BUILT-IN DEMO SCENARIO: \"Rainy Friday evening at the airport\"");
        out.println("  Runs on a separate demo copy - your own drivers and rides are untouched.");
        out.println("  " + "=".repeat(88));

        // ---- Step 1: drivers ------------------------------------------------
        out.println();
        out.println("  STEP 1 - Register 5 drivers; D5 is OFF DUTY, so 4 drivers are available.");
        out.println("  " + "-".repeat(88));
        service.addDriver("Ramesh Kumar", "KA 01 AB 1234", VehicleType.SEDAN, DriverStatus.ON_DUTY);
        service.addDriver("Suresh Patil", "KA 01 CD 5678", VehicleType.SUV, DriverStatus.ON_DUTY);
        service.addDriver("Priya Nair", "KA 05 MN 7788", VehicleType.SEDAN, DriverStatus.ON_DUTY);
        service.addDriver("Imran Khan", "KA 03 EF 9012", VehicleType.HATCHBACK, DriverStatus.ON_DUTY);
        service.addDriver("Deepak Rao", "KA 51 GH 3456", VehicleType.TEMPO_TRAVELLER, DriverStatus.OFF_DUTY);
        ConsoleFormatter.printDriverTable(out, service);

        // ---- Step 2: R1 -----------------------------------------------------
        RideRequest r1 = service.requestRide(new RideInput(
                "Meera Iyer", "Kempegowda Airport T2", "MG Road",
                8.0, 6 * 60 + 15, WeatherCondition.CLEAR, 0));
        printBlock(out, "STEP 2 - Request R1: early morning, clear weather, all 4 drivers free",
                "Shows the base fare with only the medium-distance band and no demand surge.", r1, service);

        // ---- Step 3: R2 -----------------------------------------------------
        RideRequest r2 = service.requestRide(new RideInput(
                "Rahul Verma", "Kempegowda Airport T2", "Whitefield",
                35.0, 8 * 60, WeatherCondition.RAIN, 0));
        printBlock(out, "STEP 3 - Request R2: 08:00 morning peak, 35 km, rain, no flight delay",
                "Shows very-long-distance + morning-peak + rain factors multiplying together.", r2, service);

        // ---- Step 4: R3 -----------------------------------------------------
        RideRequest r3 = service.requestRide(new RideInput(
                "Aarav Mehta", "Kempegowda Airport T2", "Electronic City",
                24.5, 18 * 60 + 30, WeatherCondition.HEAVY_RAIN, 45));
        printBlock(out, "STEP 4 - Request R3: 18:30 evening peak, heavy rain, 45 min flight delay",
                "Shows four surge factors combining (distance, time, weather, flight delay).", r3, service);

        // ---- Step 5: R4 -----------------------------------------------------
        RideRequest r4 = service.requestRide(new RideInput(
                "Sneha Reddy", "Kempegowda Airport T2", "Marathahalli",
                15.5, 18 * 60 + 40, WeatherCondition.RAIN, 20));
        printBlock(out, "STEP 5 - Request R4: overlaps R3; 3 free drivers compete with 2 active requests",
                "Shows the demand ratio at 1.50 (3 free / 2 active) and a second overlapping ride.", r4, service);

        // ---- Step 6: R5 -----------------------------------------------------
        RideRequest r5 = service.requestRide(new RideInput(
                "Vikram Singh", "Kempegowda Airport T2", "Hosur",
                42.0, 18 * 60 + 50, WeatherCondition.STORM, 90));
        printBlock(out, "STEP 6 - Request R5: 42 km in a storm, 90 min delay, 2 free drivers for 3 active requests",
                "Shows BOTH protections: raw multiplier is clamped at x3.00 and the fare is capped at Rs. 2,000.",
                r5, service);

        // ---- Step 7: R6 -----------------------------------------------------
        RideRequest r6 = service.requestRide(new RideInput(
                "Kavya Rao", "Kempegowda Airport T2", "Indiranagar",
                9.0, 19 * 60, WeatherCondition.RAIN, 0));
        printBlock(out, "STEP 7 - Request R6: 1 free driver (D2) for 4 active requests -> ratio 0.25",
                "Shows the last free driver being allocated; every on-duty driver now holds a ride.", r6, service);

        // ---- Step 8: R7 -----------------------------------------------------
        RideRequest r7 = service.requestRide(new RideInput(
                "Nikhil Jain", "Kempegowda Airport T2", "Koramangala",
                18.0, 19 * 60 + 10, WeatherCondition.RAIN, 0));
        printBlock(out, "STEP 8 - Request R7: every on-duty driver is busy in the requested window",
                "Shows conflict prevention: the request is REJECTED instead of double-booking a driver.",
                r7, service);

        // ---- Step 9: cancellation ------------------------------------------
        out.println();
        out.println("  STEP 9 - Rider Kavya Rao cancels R6; driver D2 is released for slot 19:00-19:28.");
        out.println("  " + "-".repeat(88));
        service.cancelRide(r6.getId());
        out.println("  R6 status is now " + r6.getStatus() + ". R7 stays REJECTED - rejected requests are not queued.");
        out.println();
        ConsoleFormatter.printRideTable(out, service);

        // ---- Step 10: R8 ----------------------------------------------------
        RideRequest r8 = service.requestRide(new RideInput(
                "Farhan Ali", "Kempegowda Airport T2", "Jayanagar",
                12.0, 19 * 60 + 20, WeatherCondition.RAIN, 0));
        printBlock(out, "STEP 10 - Request R8: D2 is free again because R6 was cancelled",
                "Shows that a cancellation really frees the slot: D2 takes R8, which overlaps several other rides.",
                r8, service);

        // ---- Summary --------------------------------------------------------
        List<RideRequest> allRides = service.getRides();
        long assigned = allRides.stream().filter(r -> r.getStatus() == RideStatus.ASSIGNED).count();
        long rejected = allRides.stream().filter(r -> r.getStatus() == RideStatus.REJECTED).count();
        long cancelled = allRides.stream().filter(r -> r.getStatus() == RideStatus.CANCELLED).count();

        out.println();
        out.println("  " + "=".repeat(88));
        out.println("  DEMO SUMMARY - " + allRides.size() + " requests: " + assigned + " assigned (active), "
                + rejected + " rejected, " + cancelled + " cancelled");
        out.println("  " + "=".repeat(88));
        out.println();
        ConsoleFormatter.printDriverTable(out, service);
        out.println();
        ConsoleFormatter.printRideTable(out, service);
    }

    private static void printBlock(
            PrintWriter out,
            String title,
            String insight,
            RideRequest ride,
            RideDispatchService service) {
        out.println();
        out.println("  " + title);
        ConsoleFormatter.printRideDetail(out, ride, service);
        out.println();
        ConsoleFormatter.printTakeaway(out, insight);
    }
}
