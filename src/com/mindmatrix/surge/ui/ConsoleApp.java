package com.mindmatrix.surge.ui;

import com.mindmatrix.surge.model.Driver;
import com.mindmatrix.surge.model.DriverStatus;
import com.mindmatrix.surge.model.RideInput;
import com.mindmatrix.surge.model.RideRequest;
import com.mindmatrix.surge.model.VehicleType;
import com.mindmatrix.surge.model.WeatherCondition;
import com.mindmatrix.surge.service.DemoScenario;
import com.mindmatrix.surge.service.RideDispatchService;
import com.mindmatrix.surge.util.Parsers;
import com.mindmatrix.surge.util.TimeUtil;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.PrintWriter;
import java.io.Reader;
import java.util.Locale;

/**
 * Interactive menu-driven console interface. Input and output are injected as a
 * {@link Reader} and {@link PrintWriter}, which keeps the interface testable.
 */
public final class ConsoleApp {

    private static final int RULE_WIDTH = 88;

    private final BufferedReader in;
    private final PrintWriter out;
    private final RideDispatchService service;

    public ConsoleApp(Reader in, PrintWriter out, RideDispatchService service) {
        this.in = new BufferedReader(in);
        this.out = out;
        this.service = service;
    }

    /** Runs the menu until the user chooses Exit, input ends, or the input stream closes. */
    public void run() {
        printBanner();
        try {
            while (true) {
                printMenu();
                String choice = readLine("  Select an option: ");
                if (choice == null) {
                    out.println();
                    out.println("  Input closed. Goodbye.");
                    return;
                }
                String trimmed = choice.trim();
                if (trimmed.isEmpty()) {
                    continue;
                }
                try {
                    switch (trimmed) {
                        case "1" -> addDriverFlow();
                        case "2" -> changeDutyFlow();
                        case "3" -> requestRideFlow();
                        case "4" -> {
                            heading("DRIVERS");
                            ConsoleFormatter.printDriverTable(out, service);
                        }
                        case "5" -> viewRidesFlow();
                        case "6" -> viewDriverScheduleFlow();
                        case "7" -> cancelRideFlow();
                        case "8" -> DemoScenario.run(out);
                        case "9" -> ConsoleFormatter.printPricingRules(out);
                        case "0" -> {
                            out.println();
                            out.println("  Goodbye. Drive safe!");
                            return;
                        }
                        default -> {
                            out.println();
                            out.println("  [!] Invalid option \"" + trimmed + "\". Enter a number from 0 to 9.");
                            continue;
                        }
                    }
                } catch (IllegalArgumentException | IllegalStateException ex) {
                    out.println();
                    out.println("  [!] " + ex.getMessage());
                }
                out.println();
            }
        } catch (EndOfInputException ex) {
            out.println();
            out.println("  Input closed. Goodbye.");
        }
    }

    // ---- Flows --------------------------------------------------------------

    private void addDriverFlow() {
        heading("ADD A DRIVER");
        String name = Parsers.parseRequiredText(requireLine("  Driver name: "), "Driver name");
        String vehicleNumber = Parsers.parseRequiredText(
                requireLine("  Vehicle number (e.g. KA 01 AB 1234): "), "Vehicle number");
        VehicleType type = VehicleType.parse(requireLine("  Vehicle type (hatchback/sedan/suv/tempo): "));
        String statusText = requireLine("  Duty status (on/off) [on]: ");
        DriverStatus status = statusText.isBlank() ? DriverStatus.ON_DUTY : parseDutyStatus(statusText);

        Driver driver = service.addDriver(name, vehicleNumber, type, status);
        out.println("  [OK] Added " + driver.describe() + " - " + driver.getStatus().getLabel() + ".");
    }

    private void changeDutyFlow() {
        heading("CHANGE DRIVER DUTY STATUS");
        if (service.getDrivers().isEmpty()) {
            out.println("  No drivers registered yet. Use option 1 to add a driver or option 8 for the demo.");
            return;
        }
        ConsoleFormatter.printDriverTable(out, service);
        String driverId = requireLine("  Driver ID (e.g. D1): ");
        DriverStatus status = parseDutyStatus(requireLine("  New duty status (on/off): "));

        Driver driver = service.setDriverStatus(driverId, status);
        out.println("  [OK] " + driver.describe() + " is now " + driver.getStatus().getLabel() + ".");
        if (driver.isOnDuty()) {
            out.println("  Available for requests whose slot does not overlap its existing rides.");
        } else {
            out.println("  Will not receive new requests. Existing assigned rides are kept.");
        }
    }

    private void requestRideFlow() {
        heading("NEW RIDE REQUEST");
        String rider = Parsers.parseRequiredText(requireLine("  Rider name: "), "Rider name");
        String pickup = Parsers.parseRequiredText(requireLine("  Pickup location: "), "Pickup location");
        String drop = Parsers.parseRequiredText(requireLine("  Drop location: "), "Drop location");
        double distance = Parsers.parseDouble(
                requireLine("  Distance in km (0.1 - 500): "), 0.1, RideInput.MAX_DISTANCE_KM, "Distance");
        int pickupMinute = TimeUtil.parseClock(
                requireLine("  Pickup time (24-hour HH:mm, e.g. 18:30): "));
        WeatherCondition weather = WeatherCondition.parse(
                requireLine("  Weather (clear/rain/heavy_rain/storm): "));
        int delay = Parsers.parseInt(
                requireLine("  Flight delay in minutes (0 if none): "),
                0, RideInput.MAX_FLIGHT_DELAY_MINUTES, "Flight delay");

        RideInput input = new RideInput(rider, pickup, drop, distance, pickupMinute, weather, delay);
        RideRequest ride = service.requestRide(input);

        out.println();
        ConsoleFormatter.printRideDetail(out, ride, service);
        out.println();
        ConsoleFormatter.printQuickResult(out, ride, service);
    }

    private void viewRidesFlow() {
        heading("RIDE REQUESTS");
        if (service.getRides().isEmpty()) {
            out.println("  No ride requests yet. Use option 3 to request a ride or option 8 for the demo.");
            return;
        }
        ConsoleFormatter.printRideTable(out, service);
        String rideId = requireLine("  Ride ID for full pricing breakdown (Enter to skip): ");
        if (rideId.isBlank()) {
            return;
        }
        RideRequest ride = service.getRide(rideId);
        out.println();
        ConsoleFormatter.printRideDetail(out, ride, service);
    }

    private void viewDriverScheduleFlow() {
        heading("DRIVER SCHEDULE");
        if (service.getDrivers().isEmpty()) {
            out.println("  No drivers registered yet. Use option 1 to add a driver or option 8 for the demo.");
            return;
        }
        ConsoleFormatter.printDriverTable(out, service);
        String driverId = requireLine("  Driver ID (e.g. D1): ");
        Driver driver = service.getDriver(driverId);
        ConsoleFormatter.printDriverSchedule(out, service, driver);
    }

    private void cancelRideFlow() {
        heading("CANCEL A RIDE");
        if (service.getRides().isEmpty()) {
            out.println("  No ride requests yet. Nothing to cancel.");
            return;
        }
        ConsoleFormatter.printRideTable(out, service);
        String rideId = requireLine("  Ride ID to cancel: ");
        RideRequest ride = service.getRide(rideId);
        if (ride.getStatus().holdsDriverSlot()) {
            Driver driver = service.findDriver(ride.getAssignedDriverId()).orElse(null);
            String who = driver != null ? driver.describe() : String.valueOf(ride.getAssignedDriverId());
            service.cancelRide(ride.getId());
            out.println("  [OK] Ride " + ride.getId() + " cancelled. " + who
                    + " is free again for slot " + ride.getSlot().describe() + ".");
        } else {
            // Let RideRequest.cancel() produce the consistent state error message.
            ride.cancel();
        }
    }

    // ---- Presentation and input helpers -------------------------------------

    private void printBanner() {
        out.println("  " + "=".repeat(RULE_WIDTH));
        out.println("   SURGE PRICING & SLOT ALLOCATION ENGINE");
        out.println("   Dynamic ride pricing and conflict-free driver allocation for an");
        out.println("   airport shuttle and intercity cab aggregator.");
        out.println("  " + "=".repeat(RULE_WIDTH));
    }

    private void printMenu() {
        out.println();
        out.println("  " + "-".repeat(RULE_WIDTH));
        out.println("  Drivers: " + service.getDrivers().size() + " (" + service.onDutyDriverCount()
                + " on duty) | Ride requests: " + service.getRides().size()
                + " (" + service.activeRideCount() + " active)");
        out.println("  " + "-".repeat(RULE_WIDTH));
        out.println("    1. Add a driver");
        out.println("    2. Change a driver's duty status");
        out.println("    3. Request a ride (calculate fare + auto-allocate a driver)");
        out.println("    4. View drivers");
        out.println("    5. View ride requests / full pricing breakdown");
        out.println("    6. View a driver's schedule");
        out.println("    7. Cancel a ride (release the driver's slot)");
        out.println("    8. Run built-in demo scenario");
        out.println("    9. View pricing rules and caps");
        out.println("    0. Exit");
    }

    private void heading(String title) {
        out.println();
        out.println("  " + "=".repeat(RULE_WIDTH));
        out.println("  " + title);
        out.println("  " + "=".repeat(RULE_WIDTH));
    }

    private String readLine(String prompt) {
        out.print(prompt);
        out.flush();
        try {
            return in.readLine();
        } catch (IOException ex) {
            throw new EndOfInputException();
        }
    }

    private String requireLine(String prompt) {
        String line = readLine(prompt);
        if (line == null) {
            throw new EndOfInputException();
        }
        return line;
    }

    private static DriverStatus parseDutyStatus(String text) {
        if (text == null || text.isBlank()) {
            throw new IllegalArgumentException("Duty status is required (on or off).");
        }
        String normalized = text.trim().toLowerCase(Locale.ROOT).replace('-', '_').replace(' ', '_');
        return switch (normalized) {
            case "on", "on_duty" -> DriverStatus.ON_DUTY;
            case "off", "off_duty" -> DriverStatus.OFF_DUTY;
            default -> throw new IllegalArgumentException("Duty status must be \"on\" or \"off\".");
        };
    }

    /** Signals that stdin ended while a prompt was waiting for an answer. */
    private static final class EndOfInputException extends RuntimeException {
        private static final long serialVersionUID = 1L;
    }
}
