package com.mindmatrix.surge.util;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Locale;

/** Formatting helpers: Indian-grouped rupees, multipliers and fixed-width table cells. */
public final class Format {

    private Format() {
    }

    /** Rounds a money value to 2 decimals using half-up rounding. */
    public static double round2(double value) {
        return BigDecimal.valueOf(value).setScale(2, RoundingMode.HALF_UP).doubleValue();
    }

    /** Rupees with 2 decimals, e.g. {@code Rs. 2,136.00}. */
    public static String money(double value) {
        BigDecimal rounded = BigDecimal.valueOf(value).setScale(2, RoundingMode.HALF_UP);
        boolean negative = rounded.signum() < 0;
        BigDecimal absolute = rounded.abs();
        long whole = absolute.longValue();
        int paise = absolute.subtract(BigDecimal.valueOf(whole)).movePointRight(2).intValue();
        return (negative ? "-" : "") + "Rs. " + groupIndian(whole) + "." + String.format(Locale.ROOT, "%02d", paise);
    }

    /** Whole rupees, e.g. {@code Rs. 2,000}. */
    public static String moneyWhole(long value) {
        boolean negative = value < 0;
        return (negative ? "-" : "") + "Rs. " + groupIndian(Math.abs(value));
    }

    /**
     * Formats a multiplier like {@code x1.08}, {@code x2.3055} or {@code x3.00}:
     * up to 4 decimals, trailing zeros trimmed but at least 2 kept.
     */
    public static String multiplier(double value) {
        String text = String.format(Locale.ROOT, "%.4f", value);
        int decimalPoint = text.indexOf('.');
        while (text.endsWith("0") && text.length() - 1 > decimalPoint + 2) {
            text = text.substring(0, text.length() - 1);
        }
        return "x" + text;
    }

    /** Fixed-decimal number with {@code Locale.ROOT} formatting. */
    public static String fixed(double value, int decimals) {
        return String.format(Locale.ROOT, "%." + decimals + "f", value);
    }

    /** Indian digit grouping: 123456789 becomes {@code 12,34,56,789}. */
    public static String groupIndian(long value) {
        String digits = Long.toString(Math.abs(value));
        if (digits.length() <= 3) {
            return digits;
        }
        StringBuilder grouped = new StringBuilder(digits.substring(digits.length() - 3));
        int end = digits.length() - 3;
        while (end > 0) {
            int start = Math.max(0, end - 2);
            grouped.insert(0, digits.substring(start, end) + ",");
            end = start;
        }
        return grouped.toString();
    }

    public static String padRight(String text, int width) {
        String safe = text == null ? "" : text;
        if (safe.length() >= width) {
            return safe;
        }
        return safe + " ".repeat(width - safe.length());
    }

    public static String padLeft(String text, int width) {
        String safe = text == null ? "" : text;
        if (safe.length() >= width) {
            return safe;
        }
        return " ".repeat(width - safe.length()) + safe;
    }

    /** Shortens text with "..." so it never exceeds {@code maxLength} characters. */
    public static String truncate(String text, int maxLength) {
        if (text == null) {
            return "";
        }
        if (text.length() <= maxLength) {
            return text;
        }
        if (maxLength <= 3) {
            return text.substring(0, maxLength);
        }
        return text.substring(0, maxLength - 3) + "...";
    }

    public static String repeat(char ch, int count) {
        return String.valueOf(ch).repeat(Math.max(0, count));
    }
}
