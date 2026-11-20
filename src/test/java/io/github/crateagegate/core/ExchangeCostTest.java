// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2026 CrateAgeGate contributors
package io.github.crateagegate.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.OptionalInt;
import org.junit.jupiter.api.Test;

class ExchangeCostTest {

    @Test
    void fivePercentCostsTwentyKeys() {
        assertEquals(OptionalInt.of(20), ExchangeCost.keys(5.0, 1.0, 1, 0));
    }

    @Test
    void roundsUp() {
        assertEquals(OptionalInt.of(34), ExchangeCost.keys(3.0, 1.0, 1, 0)); // 33.3
        assertEquals(OptionalInt.of(3), ExchangeCost.keys(40.0, 1.0, 1, 0)); // 2.5
    }

    @Test
    void floatingPointNoiseDoesNotAddAKey() {
        assertEquals(OptionalInt.of(20), ExchangeCost.keys(4.99999999999, 1.0, 1, 0));
        assertEquals(OptionalInt.of(20), ExchangeCost.keys(5.00000000001, 1.0, 1, 0));
    }

    @Test
    void atLeastOneKey() {
        assertEquals(OptionalInt.of(1), ExchangeCost.keys(100.0, 1.0, 1, 0));
        assertEquals(OptionalInt.of(1), ExchangeCost.keys(100.0, 0.1, 1, 0));
    }

    @Test
    void chanceAboveHundredStillCostsAtLeastOne() {
        assertEquals(OptionalInt.of(1), ExchangeCost.keys(150.0, 1.0, 1, 0));
    }

    @Test
    void multiplierScalesThePrice() {
        assertEquals(OptionalInt.of(30), ExchangeCost.keys(5.0, 1.5, 1, 0));
        assertEquals(OptionalInt.of(10), ExchangeCost.keys(5.0, 0.5, 1, 0));
    }

    @Test
    void keysPerOpeningScaleThePriceBeforeRounding() {
        assertEquals(OptionalInt.of(40), ExchangeCost.keys(5.0, 1.0, 2, 0));
        assertEquals(OptionalInt.of(67), ExchangeCost.keys(3.0, 1.0, 2, 0)); // 66.7, not 2 x 34
        assertTrue(ExchangeCost.keys(5.0, 1.0, 0, 0).isEmpty());
    }

    @Test
    void maxCostRefusesMoreExpensiveRewards() {
        assertEquals(OptionalInt.of(20), ExchangeCost.keys(5.0, 1.0, 1, 20));
        assertTrue(ExchangeCost.keys(5.0, 1.0, 1, 19).isEmpty());
    }

    @Test
    void noChanceMeansNotExchangeable() {
        assertTrue(ExchangeCost.keys(0.0, 1.0, 1, 0).isEmpty());
        assertTrue(ExchangeCost.keys(-1.0, 1.0, 1, 0).isEmpty());
        assertTrue(ExchangeCost.keys(Double.NaN, 1.0, 1, 0).isEmpty());
        assertTrue(ExchangeCost.keys(Double.POSITIVE_INFINITY, 1.0, 1, 0).isEmpty());
    }

    @Test
    void badMultiplierMeansNotExchangeable() {
        assertTrue(ExchangeCost.keys(5.0, 0.0, 1, 0).isEmpty());
        assertTrue(ExchangeCost.keys(5.0, Double.NaN, 1, 0).isEmpty());
        assertTrue(ExchangeCost.keys(5.0, Double.POSITIVE_INFINITY, 1, 0).isEmpty());
    }

    @Test
    void tooLargeForAnIntMeansNotExchangeable() {
        assertTrue(ExchangeCost.keys(1e-12, 1.0, 1, 0).isEmpty());
    }
}
