// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2026 CrateAgeGate contributors
package io.github.crateagegate.exchange;

import io.github.crateagegate.CrateAgeGatePlugin;
import io.github.crateagegate.core.CrateKeyCost;
import io.github.crateagegate.core.ExchangeCost;
import io.github.crateagegate.core.ExchangeTransaction;
import io.github.crateagegate.core.RewardChance;
import io.github.crateagegate.core.Settings;
import io.github.crateagegate.text.MessageKey;
import io.github.crateagegate.text.Messages;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;
import java.util.UUID;
import java.util.logging.Level;
import io.github.crateagegate.crates.Crates;
import org.bukkit.entity.Player;
import su.nightexpress.engine.id.Identifier;
import su.nightexpress.excellentcrates.api.crate.Crate;
import su.nightexpress.excellentcrates.api.crate.component.CrateComponentKeys;
import su.nightexpress.excellentcrates.api.crate.cooldown.component.CrateCooldownComponent;
import su.nightexpress.excellentcrates.api.key.CrateKey;
import su.nightexpress.excellentcrates.api.key.balance.KeyBalanceAPI;
import su.nightexpress.excellentcrates.api.key.crate.KeyRequirementComponent;
import su.nightexpress.excellentcrates.api.key.crate.KeyRequirementEntry;
import su.nightexpress.excellentcrates.api.rarity.reward.RarityComponent;
import su.nightexpress.excellentcrates.api.reward.Reward;
import su.nightexpress.excellentcrates.api.reward.RewardsAPI;
import su.nightexpress.excellentcrates.api.reward.component.RewardComponentKeys;
import su.nightexpress.excellentcrates.api.reward.selectable.SelectableRewardsComponent;

/**
 * The key exchange: pick a reward of a crate and pay keys of that crate. Everything here runs on the main thread and
 * talks to ExcellentCrates 7 through its public API only.
 */
public final class ExchangeService {

    public static final String PERMISSION = "crateagegate.exchange";

    /** Whether a crate takes part in the exchange for a player, and if not, why. */
    public enum Availability {
        AVAILABLE,
        /** The crate has an opening cooldown (and with it, possibly an opening limit). */
        COOLDOWN,
        /** The crate's opening lets the player pick rewards instead of rolling them. */
        SELECTABLE,
        /** The crate is not paid with exactly one kind of key only. */
        NO_KEY_COST
    }

    /** The key a crate is paid with and how many keys one opening costs. */
    public record KeyCost(CrateKey key, int keysPerOpening) {
    }

    /**
     * A reward and its price for one player; an empty price means "not available in the exchange".
     *
     * @param chance the player's chance in percent to win it with one opening; 0 when the crate cannot give it now
     */
    public record Offer(Reward reward, OptionalInt cost, double chance) {
    }

    private final CrateAgeGatePlugin plugin;
    private final Set<UUID> busy = new HashSet<>();

    public ExchangeService(CrateAgeGatePlugin plugin) {
        this.plugin = plugin;
    }

    /** True when ExcellentCrates is enabled with its keys and rewards modules. */
    public boolean cratesReady() {
        return Crates.keys().isPresent() && Crates.rewards().isPresent();
    }

    /** Whether the player may use the exchange now; sends the reason when not. */
    public boolean checkAccess(Player player) {
        Messages messages = plugin.messages();
        if (!player.hasPermission(PERMISSION)) {
            messages.send(player, MessageKey.NO_PERMISSION);
            return false;
        }
        Settings settings = plugin.settings();
        if (settings.who() == Settings.Who.MINORS && !plugin.ages().isLoaded(player.getUniqueId())) {
            messages.send(player, MessageKey.GATE_TRY_AGAIN);
            return false;
        }
        if (!settings.who().allows(plugin.ages().status(player.getUniqueId()))) {
            messages.send(player, MessageKey.EXCHANGE_NOT_ALLOWED);
            return false;
        }
        if (!cratesReady()) {
            messages.send(player, MessageKey.EXCHANGE_LOADING);
            return false;
        }
        return true;
    }

    /** All crates that are not excluded, sorted by id. */
    public List<Crate> crates() {
        Settings settings = plugin.settings();
        List<Crate> result = new ArrayList<>();
        for (Crate crate : Crates.api().map(api -> api.getCratesAPI().registry().values()).orElse(Set.of())) {
            if (!settings.isCrateExcluded(crate.idString())) {
                result.add(crate);
            }
        }
        result.sort(Comparator.comparing(Crate::idString));
        return result;
    }

    public Optional<Crate> crate(String crateId) {
        Optional<Identifier> id = Crates.id(crateId);
        if (id.isEmpty() || plugin.settings().isCrateExcluded(crateId)) {
            return Optional.empty();
        }
        return Crates.api().map(api -> api.getCratesAPI().registry().get(id.get()));
    }

    /** A reward of a crate by its id, or empty. */
    public Optional<Reward> reward(Crate crate, String rewardId) {
        Optional<Identifier> id = Crates.id(rewardId);
        return id.isEmpty() ? Optional.empty() : Crates.rewards().map(api -> api.getReward(crate.id(), id.get()));
    }

    /**
     * The key and keys per opening of a crate, by the rules of {@link CrateKeyCost}. ExcellentCrates 7 lets the player
     * pay with any one of the crate's key entries, so each entry is one cost option.
     */
    public Optional<KeyCost> keyCost(Crate crate) {
        KeyRequirementComponent requirement = Crates.keyRequirement(crate);
        List<CrateKeyCost.Option> options = new ArrayList<>();
        if (requirement != null) {
            for (Map.Entry<Identifier, KeyRequirementEntry> entry : requirement.getKeyEntryMap().entrySet()) {
                int amount = entry.getValue() == null ? 0 : entry.getValue().getAmount();
                boolean valid = Crates.key(entry.getKey()).isPresent();
                options.add(new CrateKeyCost.Option(true,
                    List.of(new CrateKeyCost.Entry(true, entry.getKey().value(), amount, valid))));
            }
        }
        return CrateKeyCost.of(options).flatMap(result -> Crates.id(result.keyId()).flatMap(Crates::key)
            .map(key -> new KeyCost(key, result.keysPerOpening())));
    }

    public Availability availability(Player player, Crate crate) {
        CrateCooldownComponent cooldowns = crate.getComponentOrNull(CrateComponentKeys.COOLDOWN);
        if (cooldowns != null && (cooldowns.getGlobalCooldown().isEffectivelyEnabled()
            || cooldowns.getIndividualCooldown().isEffectivelyEnabled())) {
            return Availability.COOLDOWN;
        }
        SelectableRewardsComponent selectable = crate.getComponentOrNull(CrateComponentKeys.SELECTABLE_REWARDS);
        if (selectable != null && selectable.isEnabled()) {
            return Availability.SELECTABLE;
        }
        if (keyCost(crate).isEmpty()) {
            return Availability.NO_KEY_COST;
        }
        return Availability.AVAILABLE;
    }

    /** Every reward of the crate that is not excluded, in the crate's order, with this player's price. */
    public List<Offer> offers(Player player, Crate crate) {
        Settings settings = plugin.settings();
        Optional<KeyCost> keyCost = availability(player, crate) == Availability.AVAILABLE ? keyCost(crate) : Optional.empty();
        List<RewardChance.Candidate> candidates = candidates(player, crate);
        Map<String, Double> chances = RewardChance.percentages(candidates);
        Map<String, Double> priceChances = priceChances(settings, candidates);
        List<Offer> result = new ArrayList<>();
        for (Reward reward : Crates.rewardsOf(crate)) {
            String rewardId = Crates.rewardId(reward);
            if (settings.isRewardExcluded(crate.idString(), rewardId)) {
                continue;
            }
            Double chance = chances.get(rewardId);
            Double priceChance = priceChances.get(rewardId);
            OptionalInt cost = keyCost.isEmpty() || priceChance == null ? OptionalInt.empty()
                : ExchangeCost.keys(priceChance, settings.costMultiplier(), keyCost.get().keysPerOpening(), settings.maxCost());
            result.add(new Offer(reward, cost, chance == null ? 0.0 : chance));
        }
        return result;
    }

    /** The chance a price is worked out from: the reward's own chance, or its rarity's chance (exchange.pricing). */
    private static Map<String, Double> priceChances(Settings settings, List<RewardChance.Candidate> candidates) {
        return settings.pricing() == Settings.Pricing.RARITY
            ? RewardChance.rarityPercentages(candidates)
            : RewardChance.percentages(candidates);
    }

    /**
     * The crate's rewards for this player; excluded rewards still count, because the crate still rolls them. A reward is
     * winnable when ExcellentCrates lists it as available for the player (weight above 0, win limits and cooldowns).
     */
    private static List<RewardChance.Candidate> candidates(Player player, Crate crate) {
        Set<String> available = new HashSet<>();
        RewardsAPI rewards = Crates.rewards().orElse(null);
        if (rewards != null) {
            for (Reward reward : rewards.getAvailableRewards(crate, player)) {
                available.add(Crates.rewardId(reward));
            }
        }
        List<RewardChance.Candidate> candidates = new ArrayList<>();
        for (Reward reward : Crates.rewardsOf(crate)) {
            RarityComponent rarity = reward.getComponentOrNull(RewardComponentKeys.RARITY);
            String rarityId = rarity == null || !rarity.isEnabled() ? null : rarity.getRarityId().value();
            String rewardId = Crates.rewardId(reward);
            candidates.add(new RewardChance.Candidate(rewardId, rarityId, reward.getWeight(), available.contains(rewardId)));
        }
        return candidates;
    }

    public int keyCount(Player player, CrateKey key) {
        return Crates.keys().map(api -> api.getBalanceAPI().countKeys(player, key)).orElse(0);
    }

    /**
     * Takes the keys and gives the reward, in this order, in this one call, after checking everything again. See
     * {@link ExchangeTransaction} for what happens when a step fails.
     *
     * @param shownCost the price the player saw on the confirm page
     */
    public void confirm(Player player, String crateId, String rewardId, int shownCost) {
        UUID id = player.getUniqueId();
        if (!busy.add(id)) {
            plugin.messages().send(player, MessageKey.EXCHANGE_BUSY);
            return;
        }
        try {
            exchange(player, crateId, rewardId, shownCost);
        } finally {
            busy.remove(id);
        }
    }

    private void exchange(Player player, String crateId, String rewardId, int shownCost) {
        Messages messages = plugin.messages();
        if (!player.isOnline() || !checkAccess(player)) {
            return;
        }
        Crate crate = crate(crateId).orElse(null);
        Reward reward = crate == null ? null : reward(crate, rewardId).orElse(null);
        KeyCost keyCost = crate == null ? null : keyCost(crate).orElse(null);
        RewardsAPI rewards = Crates.rewards().orElse(null);
        KeyBalanceAPI keys = Crates.keys().map(api -> api.getBalanceAPI()).orElse(null);
        if (crate == null || reward == null || keyCost == null || rewards == null || keys == null
            || availability(player, crate) != Availability.AVAILABLE
            || plugin.settings().isRewardExcluded(crate.idString(), rewardId)) {
            messages.send(player, MessageKey.EXCHANGE_CHANGED);
            return;
        }
        Settings settings = plugin.settings();
        // Only winnable rewards have a price chance, so a reward the player can no longer win stops here.
        Double chance = priceChances(settings, candidates(player, crate)).get(rewardId);
        OptionalInt cost = chance == null ? OptionalInt.empty()
            : ExchangeCost.keys(chance, settings.costMultiplier(), keyCost.keysPerOpening(), settings.maxCost());
        if (cost.isEmpty() || cost.getAsInt() != shownCost) {
            messages.send(player, MessageKey.EXCHANGE_CHANGED);
            return;
        }
        int price = cost.getAsInt();
        CrateKey key = keyCost.key();

        ExchangeTransaction.Result result = ExchangeTransaction.run(price, new ExchangeTransaction.KeyWallet() {
            @Override
            public int count() {
                return keys.countKeys(player, key);
            }

            @Override
            public void take(int amount) {
                keys.removeKey(player, key, amount);
                // save the player file at once, so a crash after the reward cannot bring the keys back (audit 2026-12-07 #11)
                save(player);
            }

            @Override
            public void giveBack(int amount) {
                keys.addKey(player, key, amount);
                save(player);
            }
        }, () -> player.getInventory().firstEmpty() != -1, () -> {
            // Like an opening: give the reward, then count it towards the reward's win limits and cooldowns.
            rewards.getGrant().giveReward(player, crate, reward);
            rewards.getQuota().applyQuotas(player, crate, reward);
        });

        String who = player.getName() + " (" + player.getUniqueId() + ")";
        String what = "crate '" + crate.idString() + "', reward '" + rewardId + "', price " + price + " '" + key.idString() + "' keys";
        switch (result.outcome()) {
            case NOT_ENOUGH_KEYS -> messages.send(player, MessageKey.EXCHANGE_NOT_ENOUGH_KEYS,
                Messages.text("cost", price), Messages.text("keys", result.before()));
            case INVENTORY_FULL -> messages.send(player, MessageKey.EXCHANGE_INVENTORY_FULL);
            case TAKE_MISMATCH -> {
                plugin.getLogger().log(Level.WARNING, "Key exchange of " + who + " stopped before any reward: " + what
                    + "; taking removed " + result.taken() + " keys, " + result.givenBack() + " given back.", result.error());
                messages.send(player, MessageKey.EXCHANGE_FAILED);
            }
            case GIVE_FAILED -> {
                plugin.getLogger().log(Level.WARNING, "Key exchange of " + who + ": giving the reward failed after the keys "
                    + "were taken (" + what + "). The keys were NOT given back; part of the reward may have been given. "
                    + "Please check by hand.", result.error());
                messages.send(player, MessageKey.EXCHANGE_GIVE_FAILED);
            }
            case DONE -> {
                plugin.getLogger().info(who + " used the key exchange: " + what + ".");
                messages.send(player, MessageKey.EXCHANGE_SUCCESS, Messages.text("cost", price),
                    Messages.formatted("reward", reward.getPreview().getName()));
            }
        }
    }

    /** Saves the player file now; a failure is only logged (Paper saves again later). */
    private void save(Player player) {
        try {
            player.saveData();
        } catch (RuntimeException e) {
            plugin.getLogger().log(Level.WARNING, "Saving " + player.getName() + " after a key exchange failed.", e);
        }
    }
}
