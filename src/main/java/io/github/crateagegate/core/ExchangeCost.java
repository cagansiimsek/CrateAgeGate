// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2026 CrateAgeGate contributors
package io.github.crateagegate.core;

import java.util.OptionalInt;

/**
 * The key-exchange price of one reward.
 *
 * <p>price = ceil(multiplier x keysPerOpening x 100 / chancePercent), at least 1. With a multiplier of 1 this is the
 * expected number of keys spent on openings to win the reward once (a 5% reward of a crate that takes 1 key per opening
 * costs 20 keys; with 2 keys per opening, 40).
 */
public final class ExchangeCost {

    /** Absorbs floating-point noise from weight sums, so that 100 / 4.9999999999 still costs 20, not 21. */
    private static final double EPSILON = 1e-9;

    private ExchangeCost() {
    }

    /**
     * @param chancePercent  the real chance in percent of winning the reward with one opening
     * @param multiplier     {@code exchange.cost-multiplier}, greater than 0
     * @param keysPerOpening keys one opening of the crate costs, 1 or more
     * @param maxCost        {@code exchange.max-cost}; 0 means no maximum
     * @return the price in keys, or empty when the reward cannot be exchanged (no chance, bad input, above the maximum)
     */
    public static OptionalInt keys(double chancePercent, double multiplier, int keysPerOpening, int maxCost) {
        if (!(chancePercent > 0) || Double.isInfinite(chancePercent) || !(multiplier > 0) || Double.isInfinite(multiplier)
            || keysPerOpening < 1) {
            return OptionalInt.empty();
        }
        double raw = multiplier * keysPerOpening * 100.0 / chancePercent;
        double rounded = Math.max(1.0, Math.ceil(raw - EPSILON));
        if (rounded > Integer.MAX_VALUE) {
            return OptionalInt.empty();
        }
        int cost = (int) rounded;
        if (maxCost > 0 && cost > maxCost) {
            return OptionalInt.empty();
        }
        return OptionalInt.of(cost);
    }
}
