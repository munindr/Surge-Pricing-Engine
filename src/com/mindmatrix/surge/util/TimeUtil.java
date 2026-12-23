package com.mindmatrix.surge.util;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Clock, duration and parsing helpers. All output is ASCII so it prints cleanly in any console. */
public final class TimeUtil {

    public static final int MINUTES_PER_DAY = 24 * 60;

    private static final Pattern CLOCK = Pattern.compile("^(\\d{1,2})[:.](\\d{2})$");

    private TimeUtil() {
    }

    /**
     * Parses a 24-hour clock time such as {@code 18:30} or {@code 7:05} into
     * minutes from midnight.
     *
     * @throws IllegalArgumentException with a user-friendly message when invalid
     */
    public static int parseClock(String text) {
        if (text == null || text.isBlank()) {
            throw new IllegalArgumentException("Pickup time is required (24-hour HH:mm, e.g. 18:30).");
        }
        Matcher matcher = CLOCK.matcher(text.trim());
        if (!matcher.matches()) {
            throw new IllegalArgumentException("Enter the time as HH:mm in 24-hour format, e.g. 18:30.");
        }
        int hour = Integer.parseInt(matcher.group(1));
        int minute = Integer.parseInt(matcher.group(2));
        if (hour > 23 || minute > 59) {
            throw new IllegalArgumentException("Enter a valid 24-hour time between 00:00 and 23:59.");
        }
        return hour * 60 + minute;
    }

    /** Formats minutes-from-midnight as {@code HH:mm}; values past 1440 are tagged {@code (+1d)}. */
    public static String formatMinute(int minute) {
        int dayOffset = Math.floorDiv(minute, MINUTES_PER_DAY);
        int withinDay = Math.floorMod(minute, MINUTES_PER_DAY);
        String clock = String.format("%02d:%02d", withinDay / 60, withinDay % 60);
        return dayOffset > 0 ? clock + " (+" + dayOffset + "d)" : clock;
    }

    /** Estimated travel time in whole minutes, rounded up and never less than one minute. */
    public static int travelMinutes(double distanceKm, double averageSpeedKmh) {
        if (distanceKm <= 0 || averageSpeedKmh <= 0) {
            throw new IllegalArgumentException("Distance and average speed must be positive.");
        }
        // The tiny epsilon stops exact values such as 14/30*60 = 28.000000000000004 from rounding up to 29.
        double rawMinutes = distanceKm / averageSpeedKmh * 60.0;
        return Math.max(1, (int) Math.ceil(rawMinutes - 1e-9));
    }
}
