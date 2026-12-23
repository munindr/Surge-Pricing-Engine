package com.mindmatrix.surge.pricing;

/**
 * One component of the surge multiplier together with a human-readable reason.
 *
 * @param name       short factor name, e.g. "Weather"
 * @param detail     why this multiplier was chosen, e.g. "Heavy rain"
 * @param multiplier factor applied to the fare (1.00 means no surge)
 */
public record PricingFactor(String name, String detail, double multiplier) {
}
