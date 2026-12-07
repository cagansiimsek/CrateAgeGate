// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2026 CrateAgeGate contributors
package io.github.crateagegate.crates;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.bukkit.Bukkit;
import org.bukkit.inventory.ItemStack;
import su.nightexpress.engine.id.Identifier;
import su.nightexpress.excellentcrates.api.ExcellentCratesAPI;
import su.nightexpress.excellentcrates.api.crate.Crate;
import su.nightexpress.excellentcrates.api.crate.component.CrateComponentKeys;
import su.nightexpress.excellentcrates.api.key.CrateKey;
import su.nightexpress.excellentcrates.api.key.KeysAPI;
import su.nightexpress.excellentcrates.api.key.crate.KeyRequirementComponent;
import su.nightexpress.excellentcrates.api.key.crate.KeyRequirementEntry;
import su.nightexpress.excellentcrates.api.reward.Reward;
import su.nightexpress.excellentcrates.api.reward.RewardsAPI;
import su.nightexpress.excellentcrates.api.reward.crate.CrateRewardEntry;
import su.nightexpress.excellentcrates.api.reward.crate.CrateRewardsComponent;

/** Small helpers over the public ExcellentCrates 7 API (found through Bukkit's service manager). */
public final class Crates {

    private Crates() {
    }

    /** The ExcellentCrates API, when ExcellentCrates is enabled and registered it. */
    public static Optional<ExcellentCratesAPI> api() {
        return Optional.ofNullable(Bukkit.getServicesManager().load(ExcellentCratesAPI.class));
    }

    public static Optional<KeysAPI> keys() {
        return api().flatMap(ExcellentCratesAPI::getKeysAPI);
    }

    public static Optional<RewardsAPI> rewards() {
        return api().flatMap(ExcellentCratesAPI::getRewardAPI);
    }

    /** An identifier from a stored or typed id, or empty when ExcellentCrates would never accept it. */
    public static Optional<Identifier> id(String value) {
        if (value == null) {
            return Optional.empty();
        }
        try {
            return Optional.of(new Identifier(value));
        } catch (IllegalArgumentException invalid) {
            return Optional.empty();
        }
    }

    /** The crate's enabled key requirement, or null when the crate does not ask for keys. */
    public static KeyRequirementComponent keyRequirement(Crate crate) {
        KeyRequirementComponent component = crate.getComponentOrNull(CrateComponentKeys.KEY_REQUIREMENT);
        return component == null || !component.isEnabled() ? null : component;
    }

    /** Whether opening the crate costs at least one existing key (the same test ExcellentCrates' key cost uses). */
    public static boolean costsKeys(Crate crate) {
        KeyRequirementComponent component = keyRequirement(crate);
        if (component == null || !component.hasKeyEntries()) {
            return false;
        }
        KeysAPI keys = keys().orElse(null);
        for (var entry : component.getKeyEntryMap().entrySet()) {
            KeyRequirementEntry value = entry.getValue();
            if (value != null && value.getAmount() > 0 && (keys == null || keys.getRegistry().get(entry.getKey()) != null)) {
                return true;
            }
        }
        return false;
    }

    public static Optional<CrateKey> key(Identifier id) {
        return keys().map(api -> api.getRegistry().get(id));
    }

    /** The crate's rewards in the crate's own order. */
    public static List<Reward> rewardsOf(Crate crate) {
        RewardsAPI api = rewards().orElse(null);
        List<Reward> result = new ArrayList<>();
        CrateRewardsComponent component = api == null ? null : api.getRewardsComponent(crate);
        if (component == null) {
            return result;
        }
        for (CrateRewardEntry entry : component.getRewards()) {
            Reward reward = api.getReward(crate.id(), entry.getRewardId());
            if (reward != null) {
                result.add(reward);
            }
        }
        return result;
    }

    /** The reward's preview item as the crate's preview shows it, or null. */
    public static ItemStack previewItem(Reward reward) {
        return rewards().map(api -> api.getView().createPreviewItem(reward)).orElse(null);
    }

    /** The key's display item, or null. */
    public static ItemStack keyItem(CrateKey key) {
        return keys().flatMap(api -> api.getItemAPI().createDisplayItem(key)).orElse(null);
    }

    /** The reward's id inside its crate, as server owners write it. */
    public static String rewardId(Reward reward) {
        return reward.rawId().value();
    }
}
