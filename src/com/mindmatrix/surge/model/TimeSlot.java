package com.mindmatrix.surge.model;

import com.mindmatrix.surge.util.TimeUtil;

/**
 * A half-open time window {@code [startMinute, endMinute)} measured in minutes
 * from midnight of the service day. Touching windows (one ending exactly when
 * the next starts) do not overlap.
 *
 * <p>The end may exceed 1440 when a late-night ride runs past midnight; the
 * planner treats such a ride as busy until its real finish time on the next
 * day. All requests are planned against one service day.</p>
 */
public final class TimeSlot {

    private final int startMinute;
    private final int endMinute;

    public TimeSlot(int startMinute, int endMinute) {
        if (startMinute < 0 || startMinute >= TimeUtil.MINUTES_PER_DAY) {
            throw new IllegalArgumentException("Start time must be within a 24-hour day (00:00 to 23:59).");
        }
        if (endMinute <= startMinute) {
            throw new IllegalArgumentException("End time must be after the start time.");
        }
        this.startMinute = startMinute;
        this.endMinute = endMinute;
    }

    /** Builds a window starting at {@code startMinute} and lasting {@code durationMinutes}. */
    public static TimeSlot of(int startMinute, int durationMinutes) {
        if (durationMinutes <= 0) {
            throw new IllegalArgumentException("Slot duration must be positive.");
        }
        return new TimeSlot(startMinute, startMinute + durationMinutes);
    }

    public int getStartMinute() {
        return startMinute;
    }

    public int getEndMinute() {
        return endMinute;
    }

    public int durationMinutes() {
        return endMinute - startMinute;
    }

    /** True when the two windows share at least one minute. */
    public boolean overlaps(TimeSlot other) {
        if (other == null) {
            return false;
        }
        return startMinute < other.endMinute && other.startMinute < endMinute;
    }

    /** Compact form for tables, e.g. {@code 18:30-19:16} or {@code 23:15-00:01 (+1d)}. */
    public String describe() {
        return TimeUtil.formatMinute(startMinute) + "-" + TimeUtil.formatMinute(endMinute);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof TimeSlot other)) {
            return false;
        }
        return startMinute == other.startMinute && endMinute == other.endMinute;
    }

    @Override
    public int hashCode() {
        return 31 * startMinute + endMinute;
    }

    @Override
    public String toString() {
        return describe();
    }
}
