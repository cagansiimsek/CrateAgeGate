// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2026 CrateAgeGate contributors
package io.github.crateagegate.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.crateagegate.core.RewardChance.Candidate;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class RewardChanceTest {

    private static final double DELTA = 1e-9;

    @Test
    void chanceIsTheRewardWeightOverAllWinnableWeights() {
        Map<String, Double> chances = RewardChance.percentages(List.of(
            new Candidate("a", "common", 1, true),
            new Candidate("b", "rare", 3, true)));
        assertEquals(25.0, chances.get("a"), DELTA);
        assertEquals(75.0, chances.get("b"), DELTA);
    }

    @Test
    void rarityPercentagesAddUpTheChancesOfARarity() {
        // common 70, rare 25, mythic 5 -> prices 2, 4 and 20 keys with the rarity pricing.
        Map<String, Double> chances = RewardChance.rarityPercentages(List.of(
            new Candidate("c1", "common", 30, true),
            new Candidate("c2", "common", 40, true),
            new Candidate("r1", "rare", 20, true),
            new Candidate("r2", "rare", 5, true),
            new Candidate("m1", "mythic", 5, true),
            new Candidate("gone", "mythic", 10, false)));
        assertEquals(70.0, chances.get("c1"), DELTA);
        assertEquals(70.0, chances.get("c2"), DELTA);
        assertEquals(25.0, chances.get("r1"), DELTA);
        assertEquals(25.0, chances.get("r2"), DELTA);
        assertEquals(5.0, chances.get("m1"), DELTA);
        assertFalse(chances.containsKey("gone"));
        assertEquals(2, ExchangeCost.keys(chances.get("c1"), 1.0, 1, 0).getAsInt());
        assertEquals(4, ExchangeCost.keys(chances.get("r2"), 1.0, 1, 0).getAsInt());
        assertEquals(20, ExchangeCost.keys(chances.get("m1"), 1.0, 1, 0).getAsInt());
    }

    @Test
    void rewardsWithoutARarityAreTheirOwnGroup() {
        Map<String, Double> chances = RewardChance.rarityPercentages(List.of(
            new Candidate("a", null, 1, true),
            new Candidate("b", null, 3, true)));
        assertEquals(25.0, chances.get("a"), DELTA);
        assertEquals(75.0, chances.get("b"), DELTA);
    }

    @Test
    void rewardsThePlayerCannotWinAreLeftOutAndRaiseTheOthers() {
        Map<String, Double> chances = RewardChance.percentages(List.of(
            new Candidate("a", "common", 1, true),
            new Candidate("b", "common", 1, false),
            new Candidate("c", "rare", 1, true)));
        assertFalse(chances.containsKey("b"));
        assertEquals(50.0, chances.get("a"), DELTA);
        assertEquals(50.0, chances.get("c"), DELTA);
    }

    @Test
    void brokenWeightsGiveNoChanceAndDoNotSpoilTheOthers() {
        Map<String, Double> chances = RewardChance.percentages(List.of(
            new Candidate("a", "common", 1, true),
            new Candidate("zero", "common", 0, true),
            new Candidate("nan", "common", Double.NaN, true),
            new Candidate("inf", "common", Double.POSITIVE_INFINITY, true),
            new Candidate("neg", "common", -3, true)));
        assertEquals(Map.of("a", 100.0), chances);
    }

    @Test
    void nothingWinnableGivesNothing() {
        assertTrue(RewardChance.percentages(List.of()).isEmpty());
        assertTrue(RewardChance.percentages(List.of(new Candidate("a", "common", 1, false))).isEmpty());
        assertTrue(RewardChance.percentages(List.of(new Candidate("a", "common", 0, true))).isEmpty());
    }
}
