// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2026 CrateAgeGate contributors
package io.github.crateagegate.core;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The real chance one player has to win each reward of a crate with one opening, the way ExcellentCrates 7 rolls:
 * only rewards the player can win take part, and one of them is picked by its weight. Rarities no longer take part in
 * the roll; they only group rewards.
 *
 * <pre>
 * chance% = 100 x rewardWeight / sum of weights of winnable rewards
 * rarity chance% = sum of the chances of the winnable rewards of the same rarity
 * </pre>
 */
public final class RewardChance {

    /**
     * One reward of a crate.
     *
     * @param rewardId     the reward id
     * @param rarityId     the id of the reward's rarity, or null when the reward has none (it then forms its own group)
     * @param rewardWeight the reward's weight
     * @param winnable     whether the crate would let this player win it now (weight, win limits, cooldowns)
     */
    public record Candidate(String rewardId, String rarityId, double rewardWeight, boolean winnable) {
    }

    private RewardChance() {
    }

    /**
     * @return reward id to chance in percent, for every winnable reward with a chance above 0, in input order
     */
    public static Map<String, Double> percentages(List<Candidate> candidates) {
        return compute(candidates, false);
    }

    /**
     * The chance in percent of winning any reward of each reward's rarity with one opening, for the same rewards
     * {@link #percentages} returns. Used by the {@code rarity} pricing: every reward of a rarity has the same price.
     *
     * @return reward id to rarity chance in percent, in input order
     */
    public static Map<String, Double> rarityPercentages(List<Candidate> candidates) {
        return compute(candidates, true);
    }

    private static Map<String, Double> compute(List<Candidate> candidates, boolean byRarity) {
        double total = 0;
        Map<String, Double> weightPerGroup = new HashMap<>();
        for (Candidate candidate : candidates) {
            if (usable(candidate)) {
                total += candidate.rewardWeight();
                weightPerGroup.merge(group(candidate), candidate.rewardWeight(), Double::sum);
            }
        }
        Map<String, Double> result = new LinkedHashMap<>();
        if (!(total > 0) || !Double.isFinite(total)) {
            return result;
        }
        for (Candidate candidate : candidates) {
            if (!usable(candidate)) {
                continue;
            }
            double weight = byRarity ? weightPerGroup.get(group(candidate)) : candidate.rewardWeight();
            double percent = 100.0 * weight / total;
            if (percent > 0 && Double.isFinite(percent)) {
                result.put(candidate.rewardId(), percent);
            }
        }
        return result;
    }

    /** Rewards without a rarity each form their own group. */
    private static String group(Candidate candidate) {
        return candidate.rarityId() == null ? "reward:" + candidate.rewardId() : "rarity:" + candidate.rarityId();
    }

    private static boolean usable(Candidate candidate) {
        return candidate.winnable() && candidate.rewardWeight() > 0 && Double.isFinite(candidate.rewardWeight());
    }
}
