// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2026 CrateAgeGate contributors
package io.github.crateagegate.core;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The real chance one player has to win each reward of a crate with one opening, the way ExcellentCrates rolls:
 * only rewards the player can win take part; a rarity is picked by weight among the rarities that still have such a
 * reward; then a reward is picked by weight inside that rarity.
 *
 * <pre>
 * chance% = 100 x (rarityWeight / sum of weights of rarities with a winnable reward)
 *               x (rewardWeight / sum of weights of winnable rewards of the same rarity)
 * </pre>
 */
public final class RewardChance {

    /**
     * One reward of a crate.
     *
     * @param rewardId     the reward id
     * @param rarityId     the id of the reward's rarity
     * @param rewardWeight the reward's weight
     * @param rarityWeight the weight of the reward's rarity
     * @param winnable     whether the crate would let this player win it now (weight, permissions, win limits)
     */
    public record Candidate(String rewardId, String rarityId, double rewardWeight, double rarityWeight, boolean winnable) {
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
     * The chance in percent of rolling each reward's rarity with one opening (the rarity's weight over the weights of
     * the rarities that still have a winnable reward), for the same rewards {@link #percentages} returns. Used by the
     * {@code rarity} pricing: every reward of a rarity has the same price.
     *
     * @return reward id to rarity chance in percent, in input order
     */
    public static Map<String, Double> rarityPercentages(List<Candidate> candidates) {
        return compute(candidates, true);
    }

    private static Map<String, Double> compute(List<Candidate> candidates, boolean rarityOnly) {
        Map<String, Double> rarityWeights = new HashMap<>();
        Map<String, Double> rewardWeightPerRarity = new HashMap<>();
        for (Candidate candidate : candidates) {
            if (!usable(candidate)) {
                continue;
            }
            rarityWeights.putIfAbsent(candidate.rarityId(), Math.max(0.0, candidate.rarityWeight()));
            rewardWeightPerRarity.merge(candidate.rarityId(), candidate.rewardWeight(), Double::sum);
        }
        double rarityTotal = rarityWeights.values().stream().mapToDouble(Double::doubleValue).sum();

        Map<String, Double> result = new LinkedHashMap<>();
        if (!(rarityTotal > 0)) {
            return result;
        }
        for (Candidate candidate : candidates) {
            if (!usable(candidate)) {
                continue;
            }
            double rarityShare = rarityWeights.get(candidate.rarityId()) / rarityTotal;
            double rewardShare = candidate.rewardWeight() / rewardWeightPerRarity.get(candidate.rarityId());
            double percent = 100.0 * rarityShare * rewardShare;
            if (percent > 0 && Double.isFinite(percent)) {
                result.put(candidate.rewardId(), rarityOnly ? 100.0 * rarityShare : percent);
            }
        }
        return result;
    }

    private static boolean usable(Candidate candidate) {
        return candidate.winnable() && candidate.rewardWeight() > 0 && Double.isFinite(candidate.rewardWeight())
            && Double.isFinite(candidate.rarityWeight());
    }
}
