package com.mindmatrix.surge.pricing;

import java.util.List;

/**
 * Full, immutable result of a price calculation: base fare components, each
 * surge factor, the raw and applied multiplier, caps and the final whole-rupee price.
 */
public final class FareBreakdown {

    private final double baseCharge;
    private final double distanceKm;
    private final double perKmRate;
    private final double distanceCharge;
    private final int travelMinutes;
    private final double perMinuteRate;
    private final double timeCharge;
    private final double baseFare;
    private final List<PricingFactor> factors;
    private final double rawSurgeMultiplier;
    private final double appliedSurgeMultiplier;
    private final boolean multiplierCapApplied;
    private final double maxSurgeMultiplier;
    private final double surgedFare;
    private final double fareCap;
    private final boolean fareCapApplied;
    private final long finalFare;

    public FareBreakdown(
            double baseCharge,
            double distanceKm,
            double perKmRate,
            double distanceCharge,
            int travelMinutes,
            double perMinuteRate,
            double timeCharge,
            double baseFare,
            List<PricingFactor> factors,
            double rawSurgeMultiplier,
            double appliedSurgeMultiplier,
            boolean multiplierCapApplied,
            double maxSurgeMultiplier,
            double surgedFare,
            double fareCap,
            boolean fareCapApplied,
            long finalFare) {
        this.baseCharge = baseCharge;
        this.distanceKm = distanceKm;
        this.perKmRate = perKmRate;
        this.distanceCharge = distanceCharge;
        this.travelMinutes = travelMinutes;
        this.perMinuteRate = perMinuteRate;
        this.timeCharge = timeCharge;
        this.baseFare = baseFare;
        this.factors = List.copyOf(factors);
        this.rawSurgeMultiplier = rawSurgeMultiplier;
        this.appliedSurgeMultiplier = appliedSurgeMultiplier;
        this.multiplierCapApplied = multiplierCapApplied;
        this.maxSurgeMultiplier = maxSurgeMultiplier;
        this.surgedFare = surgedFare;
        this.fareCap = fareCap;
        this.fareCapApplied = fareCapApplied;
        this.finalFare = finalFare;
    }

    public double getBaseCharge() {
        return baseCharge;
    }

    public double getDistanceKm() {
        return distanceKm;
    }

    public double getPerKmRate() {
        return perKmRate;
    }

    public double getDistanceCharge() {
        return distanceCharge;
    }

    public int getTravelMinutes() {
        return travelMinutes;
    }

    public double getPerMinuteRate() {
        return perMinuteRate;
    }

    public double getTimeCharge() {
        return timeCharge;
    }

    /** Flag-fall + distance charge + time charge, before surge. */
    public double getBaseFare() {
        return baseFare;
    }

    public List<PricingFactor> getFactors() {
        return factors;
    }

    /** Product of every factor before the multiplier cap. */
    public double getRawSurgeMultiplier() {
        return rawSurgeMultiplier;
    }

    /** Multiplier actually used for billing (never above {@link #getMaxSurgeMultiplier()}). */
    public double getAppliedSurgeMultiplier() {
        return appliedSurgeMultiplier;
    }

    public boolean isMultiplierCapApplied() {
        return multiplierCapApplied;
    }

    public double getMaxSurgeMultiplier() {
        return maxSurgeMultiplier;
    }

    /** Base fare multiplied by the applied surge multiplier, before the rupee fare cap. */
    public double getSurgedFare() {
        return surgedFare;
    }

    public double getFareCap() {
        return fareCap;
    }

    public boolean isFareCapApplied() {
        return fareCapApplied;
    }

    /** Final price the rider pays, in whole rupees. */
    public long getFinalFare() {
        return finalFare;
    }

    /** Rupees saved by the absolute fare cap (0 when the cap did not apply). */
    public long getFareCapSavings() {
        return fareCapApplied ? Math.round(surgedFare) - finalFare : 0L;
    }

    public PricingFactor factor(String name) {
        for (PricingFactor factor : factors) {
            if (factor.name().equalsIgnoreCase(name)) {
                return factor;
            }
        }
        throw new IllegalArgumentException("No such pricing factor: " + name);
    }
}
