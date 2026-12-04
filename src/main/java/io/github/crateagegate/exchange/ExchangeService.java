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
import org.bukkit.entity.Player;
import su.nightexpress.excellentcrates.CratesAPI;
import su.nightexpress.excellentcrates.api.cost.CostEntry;
import su.nightexpress.excellentcrates.api.crate.Reward;
import su.nightexpress.excellentcrates.api.opening.OpeningProvider;
import su.nightexpress.excellentcrates.crate.cost.Cost;
import su.nightexpress.excellentcrates.crate.cost.entry.impl.KeyCostEntry;
import su.nightexpress.excellentcrates.crate.impl.Crate;
import su.nightexpress.excellentcrates.key.CrateKey;
import su.nightexpress.excellentcrates.key.KeyManager;
import su.nightexpress.excellentcrates.opening.selectable.SelectableProvider;

/**
 * The key exchange: pick a reward of a crate and pay keys of that crate. Everything here runs on the main thread and
 * talks to ExcellentCrates through its public classes only.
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
        NO_KEY_COST,
        /** The player may not open this crate. */
        NO_PERMISSION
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

    /** True when ExcellentCrates finished loading its crates and the reward win-limit data. */
    public boolean cratesReady() {
        return CratesAPI.isLoaded() && CratesAPI.plugin().getDataManager().isDataLoaded();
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
        for (Crate crate : CratesAPI.getCrateManager().getCrates()) {
            if (!settings.isCrateExcluded(crate.getId())) {
                result.add(crate);
            }
        }
        result.sort(Comparator.comparing(Crate::getId));
        return result;
    }

    public Optional<Crate> crate(String crateId) {
        Crate crate = CratesAPI.getCrateManager().getCrateById(crateId);
        if (crate == null || plugin.settings().isCrateExcluded(crate.getId())) {
            return Optional.empty();
        }
        return Optional.of(crate);
    }

    /** The key and keys per opening of a crate, by the rules of {@link CrateKeyCost}. */
    public Optional<KeyCost> keyCost(Crate crate) {
        List<CrateKeyCost.Option> options = new ArrayList<>();
        for (Cost cost : crate.getCosts()) {
            List<CrateKeyCost.Entry> entries = new ArrayList<>();
            for (CostEntry entry : cost.getEntries()) {
                if (entry instanceof KeyCostEntry keyEntry) {
                    entries.add(new CrateKeyCost.Entry(true, keyEntry.getKeyId(), keyEntry.getAmount(), keyEntry.isValid()));
                } else {
                    entries.add(new CrateKeyCost.Entry(false, null, 0, entry.isValid()));
                }
            }
            options.add(new CrateKeyCost.Option(cost.isEnabled(), entries));
        }
        return CrateKeyCost.of(options).flatMap(result -> Optional.ofNullable(keys().getKeyById(result.keyId()))
            .map(key -> new KeyCost(key, result.keysPerOpening())));
    }

    public Availability availability(Player player, Crate crate) {
        if (crate.isOpeningCooldownEnabled()) {
            return Availability.COOLDOWN;
        }
        if (isSelectable(crate)) {
            return Availability.SELECTABLE;
        }
        if (keyCost(crate).isEmpty()) {
            return Availability.NO_KEY_COST;
        }
        if (!crate.hasPermission(player)) {
            return Availability.NO_PERMISSION;
        }
        return Availability.AVAILABLE;
    }

    /** Same choice as ExcellentCrates' opening manager: the crate's opening provider when openings are enabled. */
    private static boolean isSelectable(Crate crate) {
        if (!crate.isOpeningEnabled()) {
            return false;
        }
        OpeningProvider provider = CratesAPI.plugin().getOpeningManager().getProviderById(crate.getOpeningId());
        return provider instanceof SelectableProvider;
    }

    /** Every reward of the crate that is not excluded, in the crate's order, with this player's price. */
    public List<Offer> offers(Player player, Crate crate) {
        Settings settings = plugin.settings();
        Optional<KeyCost> keyCost = availability(player, crate) == Availability.AVAILABLE ? keyCost(crate) : Optional.empty();
        List<RewardChance.Candidate> candidates = candidates(player, crate);
        Map<String, Double> chances = RewardChance.percentages(candidates);
        Map<String, Double> priceChances = priceChances(settings, candidates);
        List<Offer> result = new ArrayList<>();
        for (Reward reward : crate.getRewards()) {
            if (settings.isRewardExcluded(crate.getId(), reward.getId())) {
                continue;
            }
            Double chance = chances.get(reward.getId());
            Double priceChance = priceChances.get(reward.getId());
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

    /** The crate's rewards for this player; excluded rewards still count, because the crate still rolls them. */
    private static List<RewardChance.Candidate> candidates(Player player, Crate crate) {
        List<RewardChance.Candidate> candidates = new ArrayList<>();
        for (Reward reward : crate.getRewards()) {
            candidates.add(new RewardChance.Candidate(reward.getId(), reward.getRarity().getId(), reward.getWeight(),
                reward.getRarity().getWeight(), reward.canWin(player)));
        }
        return candidates;
    }

    public int keyCount(Player player, CrateKey key) {
        return keys().getKeysAmount(player, key);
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
        Reward reward = crate == null ? null : crate.getReward(rewardId);
        KeyCost keyCost = crate == null ? null : keyCost(crate).orElse(null);
        if (crate == null || reward == null || keyCost == null || availability(player, crate) != Availability.AVAILABLE
            || plugin.settings().isRewardExcluded(crate.getId(), reward.getId()) || !reward.canWin(player)) {
            messages.send(player, MessageKey.EXCHANGE_CHANGED);
            return;
        }
        Settings settings = plugin.settings();
        Double chance = priceChances(settings, candidates(player, crate)).get(reward.getId());
        OptionalInt cost = chance == null ? OptionalInt.empty()
            : ExchangeCost.keys(chance, settings.costMultiplier(), keyCost.keysPerOpening(), settings.maxCost());
        if (cost.isEmpty() || cost.getAsInt() != shownCost) {
            messages.send(player, MessageKey.EXCHANGE_CHANGED);
            return;
        }
        int price = cost.getAsInt();
        CrateKey key = keyCost.key();
        KeyManager keys = keys();

        ExchangeTransaction.Result result = ExchangeTransaction.run(price, new ExchangeTransaction.KeyWallet() {
            @Override
            public int count() {
                return keys.getKeysAmount(player, key);
            }

            @Override
            public void take(int amount) {
                keys.takeKey(player, key, amount);
            }

            @Override
            public void giveBack(int amount) {
                keys.giveKey(player, key, amount);
            }
        }, () -> player.getInventory().firstEmpty() != -1, () -> reward.give(player));

        String who = player.getName() + " (" + player.getUniqueId() + ")";
        String what = "crate '" + crate.getId() + "', reward '" + reward.getId() + "', price " + price + " '" + key.getId() + "' keys";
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
                    Messages.formatted("reward", reward.getName()));
            }
        }
    }

    private static KeyManager keys() {
        return CratesAPI.getKeyManager();
    }
}
