// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2026 CrateAgeGate contributors
package io.github.crateagegate.exchange;

import io.github.crateagegate.CrateAgeGatePlugin;
import io.github.crateagegate.menu.Menu;
import io.github.crateagegate.text.MessageKey;
import io.github.crateagegate.text.Messages;
import java.util.List;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import io.github.crateagegate.crates.Crates;
import su.nightexpress.excellentcrates.api.crate.Crate;
import su.nightexpress.excellentcrates.api.key.CrateKey;
import su.nightexpress.excellentcrates.api.reward.Reward;

/**
 * The confirm page. It remembers only ids and the price shown; {@link ExchangeService#confirm} checks everything again.
 * A page can be confirmed once.
 */
public final class ConfirmMenu extends Menu {

    private static final int CONFIRM_SLOT = 11;
    private static final int REWARD_SLOT = 13;
    private static final int CANCEL_SLOT = 15;

    private final CrateAgeGatePlugin plugin;
    private final String crateId;
    private final String rewardId;
    private final int cost;
    private final int returnPage;
    private boolean used;

    public ConfirmMenu(CrateAgeGatePlugin plugin, Player player, String crateId, String rewardId, int cost, int returnPage) {
        super(27, plugin.messages().component(MessageKey.EXCHANGE_CONFIRM_TITLE));
        this.plugin = plugin;
        this.crateId = crateId;
        this.rewardId = rewardId;
        this.cost = cost;
        this.returnPage = returnPage;
        Messages m = plugin.messages();
        ExchangeService exchange = plugin.exchange();
        Crate crate = exchange.crate(crateId).orElse(null);
        Reward reward = crate == null ? null : exchange.reward(crate, rewardId).orElse(null);
        CrateKey key = crate == null ? null : exchange.keyCost(crate).map(ExchangeService.KeyCost::key).orElse(null);
        int keys = key == null ? 0 : exchange.keyCount(player, key);
        String rewardName = reward == null ? rewardId : reward.getPreview().getName();

        decorate();
        if (reward != null) {
            getInventory().setItem(REWARD_SLOT, displayCopy(Crates.previewItem(reward), Material.PAPER));
        }
        getInventory().setItem(CONFIRM_SLOT, button(Material.LIME_CONCRETE,
            m.itemText(MessageKey.EXCHANGE_CONFIRM_NAME, Messages.text("cost", cost)),
            m.itemLines(MessageKey.EXCHANGE_CONFIRM_LORE, Messages.text("cost", cost), Messages.text("keys", keys),
                Messages.formatted("reward", rewardName))));
        getInventory().setItem(CANCEL_SLOT, button(Material.RED_CONCRETE, m.itemText(MessageKey.EXCHANGE_CANCEL_NAME), List.of()));
    }

    @Override
    public void click(Player player, int slot) {
        if (used) {
            return;
        }
        if (slot == CANCEL_SLOT) {
            used = true;
            plugin.openLater(player, () -> new RewardsMenu(plugin, player, crateId, returnPage));
        } else if (slot == CONFIRM_SLOT) {
            used = true;
            // Next tick, in one go: close the menu, then take the keys and give the reward.
            plugin.getServer().getScheduler().runTask(plugin, () -> {
                if (!player.isOnline()) {
                    return;
                }
                if (player.getOpenInventory().getTopInventory().getHolder(false) == this) {
                    player.closeInventory();
                }
                plugin.exchange().confirm(player, crateId, rewardId, cost);
            });
        }
    }
}
