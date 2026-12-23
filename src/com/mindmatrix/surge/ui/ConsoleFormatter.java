package com.mindmatrix.surge.ui;

import com.mindmatrix.surge.model.Driver;
import com.mindmatrix.surge.model.RideInput;
import com.mindmatrix.surge.model.RideRequest;
import com.mindmatrix.surge.model.RideStatus;
import com.mindmatrix.surge.pricing.FareBreakdown;
import com.mindmatrix.surge.pricing.PricingFactor;
import com.mindmatrix.surge.pricing.PricingPolicy;
import com.mindmatrix.surge.service.RideDispatchService;
import com.mindmatrix.surge.util.Format;
import com.mindmatrix.surge.util.TimeUtil;

import java.io.PrintWriter;
import java.util.List;
import java.util.stream.Collectors;

/**
 * All console presentation lives here: tables, fare explanations and the pricing
 * rule sheet. Everything is plain ASCII so the output looks right in any terminal.
 */
public final class ConsoleFormatter {

    private static final int RULE_WIDTH = 88;
    private static final int ROW_LABEL_WIDTH = 60;
    private static final int ROW_VALUE_WIDTH = 22;

    private ConsoleFormatter() {
    }

    // ---- Ride detail --------------------------------------------------------

    /** Prints the pricing explanation followed by the driver allocation outcome. */
    public static void printRideDetail(PrintWriter out, RideRequest ride, RideDispatchService service) {
        printFareExplanation(out, ride);
        out.println();
        printAllocation(out, ride, service);
    }

    /** Prints every pricing step: base fare, five surge factors, caps and final price. */
    public static void printFareExplanation(PrintWriter out, RideRequest ride) {
        RideInput input = ride.getInput();
        FareBreakdown fare = ride.getFare();

        out.println("  " + Format.repeat('-', RULE_WIDTH));
        out.println("  PRICING EXPLANATION - Ride " + ride.getId() + " | " + input.riderName());
        out.println("  " + Format.repeat('-', RULE_WIDTH));
        out.println("  Route      : " + input.pickupLocation() + " -> " + input.dropLocation());
        out.println("  Trip       : " + Format.fixed(input.distanceKm(), 1) + " km | pickup "
                + TimeUtil.formatMinute(input.pickupMinute()) + " | weather " + input.weather().getLabel()
                + " | flight delay " + input.flightDelayMinutes() + " min");
        out.println("  Driver slot: " + ride.getSlot().describe() + " (estimated travel " + fare.getTravelMinutes()
                + " min + " + PricingPolicy.PICKUP_BUFFER_MINUTES + " min pickup/handover buffer)");
        out.println();

        heading(out, "BASE FARE (before surge)");
        row(out, "    Flag-fall charge", Format.money(fare.getBaseCharge()));
        row(out, "    Distance  " + Format.fixed(fare.getDistanceKm(), 1) + " km x "
                + Format.money(fare.getPerKmRate()) + "/km", Format.money(fare.getDistanceCharge()));
        row(out, "    Time      " + fare.getTravelMinutes() + " min x "
                + Format.money(fare.getPerMinuteRate()) + "/min", Format.money(fare.getTimeCharge()));
        row(out, "    Base fare (flag-fall + distance + time)", Format.money(fare.getBaseFare()));
        out.println();

        heading(out, "SURGE FACTORS");
        int index = 1;
        for (PricingFactor factor : fare.getFactors()) {
            factorRow(out, index++, factor);
        }
        out.println();
        row(out, "Raw surge multiplier (product of all five factors)", Format.multiplier(fare.getRawSurgeMultiplier()));
        if (fare.isMultiplierCapApplied()) {
            row(out, "CAP APPLIED: raw multiplier exceeds the multiplier cap",
                    Format.multiplier(fare.getMaxSurgeMultiplier()) + " (max)");
        } else {
            row(out, "Multiplier cap check (maximum " + Format.multiplier(fare.getMaxSurgeMultiplier()) + ")",
                    "within cap");
        }
        row(out, "Applied surge multiplier", Format.multiplier(fare.getAppliedSurgeMultiplier()));
        out.println();

        heading(out, "FINAL PRICE");
        row(out, "Base fare " + Format.money(fare.getBaseFare()) + " x applied multiplier "
                + Format.multiplier(fare.getAppliedSurgeMultiplier()), Format.money(fare.getSurgedFare()));
        if (fare.isFareCapApplied()) {
            row(out, "CAP APPLIED: surged fare exceeds the maximum fare cap", Format.money(fare.getFareCap()));
            row(out, "Fare-cap saving for the rider", Format.money(fare.getFareCapSavings()));
        } else {
            row(out, "Maximum fare cap (not reached)", Format.money(fare.getFareCap()));
        }
        String finalLabel = ride.getStatus() == RideStatus.REJECTED
                ? "FINAL QUOTED PRICE (not charged - request rejected)"
                : "FINAL RIDE PRICE";
        row(out, finalLabel, Format.money(fare.getFinalFare()));
    }

    /** Prints who received the ride, why, or why no driver could be allocated. */
    public static void printAllocation(PrintWriter out, RideRequest ride, RideDispatchService service) {
        heading(out, "DRIVER ALLOCATION");
        Driver driver = ride.getAssignedDriverId() == null
                ? null
                : service.findDriver(ride.getAssignedDriverId()).orElse(null);
        String driverText = driver != null ? driver.describe() : String.valueOf(ride.getAssignedDriverId());

        switch (ride.getStatus()) {
            case ASSIGNED -> {
                wrapped(out, "Outcome", "ASSIGNED to " + driverText);
                wrapped(out, "Why", ride.getAllocationNote());
            }
            case REJECTED -> {
                wrapped(out, "Outcome", "REJECTED - no driver allocated, slot left unassigned");
                wrapped(out, "Why", ride.getRejectionReason());
            }
            case CANCELLED -> {
                wrapped(out, "Outcome", "CANCELLED - driver slot released and free again");
                wrapped(out, "Was", driverText + " (slot " + ride.getSlot().describe() + ")");
            }
        }
    }

    /** Prints the wrapped "takeaway" note used after each built-in demo step. */
    public static void printTakeaway(PrintWriter out, String text) {
        wrapped(out, "TAKEAWAY", text);
    }

    /** One-line result used after every manual booking in the interactive console. */
    public static void printQuickResult(PrintWriter out, RideRequest ride, RideDispatchService service) {
        if (ride.getStatus() == RideStatus.ASSIGNED) {
            Driver driver = service.findDriver(ride.getAssignedDriverId()).orElse(null);
            String who = driver != null ? driver.describe() : ride.getAssignedDriverId();
            out.println("  [OK] Ride " + ride.getId() + " ASSIGNED to " + who
                    + " | slot " + ride.getSlot().describe()
                    + " | final price " + Format.money(ride.getFare().getFinalFare()));
        } else {
            out.println("  [NO DRIVER] Ride " + ride.getId() + " REJECTED | " + ride.getRejectionReason());
        }
    }

    // ---- Tables -------------------------------------------------------------

    /** Driver roster with duty status and the slots each driver currently holds. */
    public static void printDriverTable(PrintWriter out, RideDispatchService service) {
        List<Driver> drivers = service.getDrivers();
        if (drivers.isEmpty()) {
            out.println("  No drivers registered yet. Use option 1 to add one.");
            return;
        }
        out.println("  " + Format.padRight("ID", 5) + Format.padRight("Driver", 19)
                + Format.padRight("Vehicle", 14) + Format.padRight("Type", 16)
                + Format.padRight("Duty", 10) + "Active slot(s)");
        out.println("  " + Format.repeat('-', RULE_WIDTH));
        for (Driver driver : drivers) {
            List<RideRequest> active = service.activeRidesForDriver(driver);
            String slots;
            if (!active.isEmpty()) {
                slots = active.stream().map(ride -> ride.getSlot().describe()).collect(Collectors.joining(", "));
            } else {
                slots = driver.isOnDuty() ? "free" : "-";
            }
            out.println("  " + Format.padRight(driver.getId(), 5)
                    + Format.padRight(Format.truncate(driver.getName(), 18), 19)
                    + Format.padRight(Format.truncate(driver.getVehicleNumber(), 13), 14)
                    + Format.padRight(Format.truncate(driver.getVehicleType().getLabel(), 15), 16)
                    + Format.padRight(driver.getStatus().getLabel(), 10)
                    + slots);
        }
    }

    /** Compact list of every ride request in arrival order. */
    public static void printRideTable(PrintWriter out, RideDispatchService service) {
        List<RideRequest> rides = service.getRides();
        if (rides.isEmpty()) {
            out.println("  No ride requests yet. Use option 3 to request a ride.");
            return;
        }
        out.println("  " + Format.padRight("ID", 5) + Format.padRight("Rider", 18)
                + Format.padRight("Driver slot", 19) + Format.padRight("Status", 10)
                + Format.padRight("Driver", 8) + Format.padLeft("Final fare", 12));
        out.println("  " + Format.repeat('-', 74));
        for (RideRequest ride : rides) {
            String driverCell = ride.getAssignedDriverId() == null ? "-" : ride.getAssignedDriverId();
            out.println("  " + Format.padRight(ride.getId(), 5)
                    + Format.padRight(Format.truncate(ride.getInput().riderName(), 17), 18)
                    + Format.padRight(ride.getSlot().describe(), 19)
                    + Format.padRight(ride.getStatus().name(), 10)
                    + Format.padRight(driverCell, 8)
                    + Format.padLeft(Format.moneyWhole(ride.getFare().getFinalFare()), 12));
        }
    }

    /** Chronological schedule for one driver. */
    public static void printDriverSchedule(PrintWriter out, RideDispatchService service, Driver driver) {
        List<RideRequest> active = service.activeRidesForDriver(driver);
        out.println();
        out.println("  Driver  : " + driver.describe());
        out.println("  Duty    : " + driver.getStatus().getLabel());
        out.println("  Load    : " + active.size() + " assigned ride(s), "
                + service.scheduledMinutesForDriver(driver) + " scheduled minute(s)");
        if (active.isEmpty()) {
            out.println("  Schedule: no assigned rides - every slot is free while on duty.");
            return;
        }
        out.println();
        out.println("  " + Format.padRight("Slot", 19) + Format.padRight("Ride", 6)
                + Format.padRight("Rider", 18) + Format.padRight("Route", 32) + Format.padLeft("Final fare", 12));
        out.println("  " + Format.repeat('-', 87));
        for (RideRequest ride : active) {
            String route = ride.getInput().pickupLocation() + " -> " + ride.getInput().dropLocation();
            out.println("  " + Format.padRight(ride.getSlot().describe(), 19)
                    + Format.padRight(ride.getId(), 6)
                    + Format.padRight(Format.truncate(ride.getInput().riderName(), 17), 18)
                    + Format.padRight(Format.truncate(route, 31), 32)
                    + Format.padLeft(Format.moneyWhole(ride.getFare().getFinalFare()), 12));
        }
    }

    // ---- Pricing rule sheet -------------------------------------------------

    public static void printPricingRules(PrintWriter out) {
        out.println();
        out.println("  " + Format.repeat('=', RULE_WIDTH));
        out.println("  PRICING RULES AND CAPS");
        out.println("  " + Format.repeat('=', RULE_WIDTH));
        out.println("  Base fare  : flag-fall Rs. 40 + (km x Rs. 13.00) + (travel min x Rs. 1.50)");
        out.println("  Travel time: ceil(km / 30 km/h x 60), at least 1 minute");
        out.println("  Driver slot: pickup start -> pickup start + travel min + 10 min pickup/handover buffer");
        out.println();
        out.println("  Factor         Band                                   Multiplier");
        out.println("  " + Format.repeat('-', 70));
        out.println("  Distance       0 - 5 km                                      x1.00");
        out.println("                 more than 5 - 15 km                           x1.08");
        out.println("                 more than 15 - 30 km                          x1.15");
        out.println("                 more than 30 km                               x1.25");
        out.println("  Time of day    07:00 - 09:59 (morning peak)                  x1.25");
        out.println("                 17:00 - 20:59 (evening peak)                  x1.25");
        out.println("                 22:00 - 04:59 (late night)                    x1.20");
        out.println("                 all other times                               x1.00");
        out.println("  Weather        clear / rain / heavy rain / storm   x1.00 / x1.20 / x1.35 / x1.50");
        out.println("  Flight delay   0 / 1-30 / 31-60 / more than 60 min  x1.00 / x1.08 / x1.15 / x1.20");
        out.println("  Demand ratio   >= 2.00                                        x1.00");
        out.println("                 1.00 - 1.99                                    x1.10");
        out.println("                 0.50 - 0.99                                    x1.30");
        out.println("                 0.25 - 0.49                                    x1.55");
        out.println("                 below 0.25 (including 0 free drivers)          x1.85");
        out.println();
        out.println("  Demand ratio = on-duty drivers free in the slot / active requests overlapping the");
        out.println("                 slot (existing assigned rides + this new request).");
        out.println();
        out.println("  Raw multiplier   = product of all five factors above");
        out.println("  Multiplier cap   = raw multiplier is clamped to a maximum of x3.00");
        out.println("  Fare cap         = final price is capped at Rs. 2,000 per ride");
        out.println("  Rounding         = final price is rounded to the nearest rupee");
        out.println();
        out.println("  Allocation: the least-loaded free on-duty driver is chosen (fewest assigned");
        out.println("  rides, then fewest scheduled minutes, then registration order). A driver is");
        out.println("  never given two rides whose slots overlap; touching slots are allowed.");
    }

    // ---- Formatting helpers -------------------------------------------------

    private static void heading(PrintWriter out, String title) {
        out.println("  " + title);
    }

    private static void row(PrintWriter out, String label, String value) {
        out.println("    " + Format.padRight(label, ROW_LABEL_WIDTH) + Format.padLeft(value, ROW_VALUE_WIDTH));
    }

    private static void factorRow(PrintWriter out, int index, PricingFactor factor) {
        String prefix = "    " + index + ". " + Format.padRight(factor.name(), 13);
        String detail = Format.padRight(Format.truncate(factor.detail(), 53), 53);
        String multiplier = Format.padLeft(Format.multiplier(factor.multiplier()), 13);
        out.println(prefix + detail + multiplier);
    }

    private static void wrapped(PrintWriter out, String label, String text) {
        String firstPrefix = "    " + Format.padRight(label, 8) + ": ";
        String continuation = " ".repeat(firstPrefix.length());
        int width = 96;
        String[] words = text.split("\\s+");
        StringBuilder line = new StringBuilder(firstPrefix);
        String prefix = firstPrefix;
        for (String word : words) {
            if (word.isEmpty()) {
                continue;
            }
            if (line.length() > prefix.length() && line.length() + 1 + word.length() > width) {
                out.println(line);
                line = new StringBuilder(continuation);
                prefix = continuation;
                line.append(word);
            } else {
                if (line.length() > prefix.length()) {
                    line.append(' ');
                }
                line.append(word);
            }
        }
        if (line.length() > 0) {
            out.println(line);
        }
    }
}
