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
    void oneRarityUsesRewardWeightsOnly() {
        Map<String, Double> chances = RewardChance.percentages(List.of(
            new Candidate("a", "common", 1, 70, true),
            new Candidate("b", "common", 3, 70, true)));
        assertEquals(25.0, chances.get("a"), DELTA);
        assertEquals(75.0, chances.get("b"), DELTA);
    }

    @Test
    void rarityPercentagesGiveEveryRewardItsRarityChance() {
        // common 70, rare 25, mythic 5 -> prices 2, 4 and 20 keys with the rarity pricing.
        Map<String, Double> chances = RewardChance.rarityPercentages(List.of(
            new Candidate("c1", "common", 4, 70, true),
            new Candidate("c2", "common", 6, 70, true),
            new Candidate("r1", "rare", 10, 25, true),
            new Candidate("r2", "rare", 1, 25, true),
            new Candidate("m1", "mythic", 10, 5, true),
            new Candidate("gone", "mythic", 10, 5, false)));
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
    void rarityPercentagesSkipRaritiesWithNothingLeftToWin() {
        // The only mythic reward is owned already: common and rare share the whole chance.
        Map<String, Double> chances = RewardChance.rarityPercentages(List.of(
            new Candidate("c1", "common", 1, 70, true),
            new Candidate("r1", "rare", 1, 25, true),
            new Candidate("m1", "mythic", 1, 5, false)));
        assertEquals(100.0 * 70 / 95, chances.get("c1"), DELTA);
        assertEquals(100.0 * 25 / 95, chances.get("r1"), DELTA);
    }

    @Test
    void rarityWeightsSplitTheChanceFirst() {
        // common 70, rare 25, mythic 5 -> the single mythic reward has 5%, so it costs 20 keys.
        Map<String, Double> chances = RewardChance.percentages(List.of(
            new Candidate("c1", "common", 4, 70, true),
            new Candidate("c2", "common", 6, 70, true),
            new Candidate("r1", "rare", 10, 25, true),
            new Candidate("m1", "mythic", 10, 5, true)));
        assertEquals(28.0, chances.get("c1"), DELTA);
        assertEquals(42.0, chances.get("c2"), DELTA);
        assertEquals(25.0, chances.get("r1"), DELTA);
        assertEquals(5.0, chances.get("m1"), DELTA);
        assertEquals(100.0, chances.values().stream().mapToDouble(Double::doubleValue).sum(), DELTA);
    }

    @Test
    void rewardsThePlayerCannotWinAreLeftOutAndRaiseTheOthers() {
        Map<String, Double> chances = RewardChance.percentages(List.of(
            new Candidate("a", "common", 1, 50, true),
            new Candidate("b", "common", 1, 50, false),
            new Candidate("c", "rare", 1, 50, true)));
        assertFalse(chances.containsKey("b"));
        assertEquals(50.0, chances.get("a"), DELTA);
        assertEquals(50.0, chances.get("c"), DELTA);
    }

    @Test
    void aRarityWithoutWinnableRewardsDropsOut() {
        Map<String, Double> chances = RewardChance.percentages(List.of(
            new Candidate("a", "common", 1, 70, true),
            new Candidate("m", "mythic", 1, 30, false)));
        assertEquals(100.0, chances.get("a"), DELTA);
        assertEquals(1, chances.size());
    }

    @Test
    void zeroWeightsGiveNoChance() {
        Map<String, Double> chances = RewardChance.percentages(List.of(
            new Candidate("zeroReward", "common", 0, 70, true),
            new Candidate("a", "common", 1, 70, true),
            new Candidate("zeroRarity", "never", 5, 0, true)));
        assertFalse(chances.containsKey("zeroReward"));
        assertFalse(chances.containsKey("zeroRarity"));
        assertEquals(100.0, chances.get("a"), DELTA);
    }

    @Test
    void brokenWeightsGiveNoChanceAndDoNotSpoilTheOthers() {
        Map<String, Double> chances = RewardChance.percentages(List.of(
            new Candidate("a", "common", 1, 50, true),
            new Candidate("nanReward", "common", Double.NaN, 50, true),
            new Candidate("infReward", "common", Double.POSITIVE_INFINITY, 50, true),
            new Candidate("negReward", "common", -3, 50, true),
            new Candidate("nanRarity", "odd", 1, Double.NaN, true),
            new Candidate("infRarity", "huge", 1, Double.POSITIVE_INFINITY, true),
            new Candidate("negRarity", "minus", 1, -10, true)));
        assertEquals(Map.of("a", 100.0), chances);
    }

    @Test
    void nothingWinnableGivesNothing() {
        assertTrue(RewardChance.percentages(List.of()).isEmpty());
        assertTrue(RewardChance.percentages(List.of(new Candidate("a", "common", 1, 70, false))).isEmpty());
        assertTrue(RewardChance.percentages(List.of(new Candidate("a", "common", 1, 0, true))).isEmpty());
    }
}
