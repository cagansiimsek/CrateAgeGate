// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2026 CrateAgeGate contributors
package io.github.crateagegate.exchange;

import io.github.crateagegate.CrateAgeGatePlugin;
import io.github.crateagegate.core.ChanceFormat;
import io.github.crateagegate.core.MenuLayout;
import io.github.crateagegate.core.PageLayout;
import io.github.crateagegate.exchange.ExchangeService.Offer;
import io.github.crateagegate.menu.Menu;
import io.github.crateagegate.text.MessageKey;
import io.github.crateagegate.text.Messages;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import io.github.crateagegate.crates.Crates;
import su.nightexpress.excellentcrates.api.crate.Crate;
import su.nightexpress.excellentcrates.api.key.CrateKey;

/** Exchange menu 2: the rewards of one crate with their chance, price and the player's keys. */
public final class RewardsMenu extends Menu {

    private record Choice(String rewardId, int cost) {
    }

    private final CrateAgeGatePlugin plugin;
    private final String crateId;
    private final int page;
    private final boolean hasPrevious;
    private final boolean hasNext;
    private final Map<Integer, Choice> choiceBySlot = new HashMap<>();

    public RewardsMenu(CrateAgeGatePlugin plugin, Player player, String crateId, int requestedPage) {
        super(CratesMenu.SIZE, plugin.messages().component(MessageKey.EXCHANGE_REWARDS_TITLE, crateName(plugin, crateId)));
        this.plugin = plugin;
        this.crateId = crateId;
        Messages m = plugin.messages();
        ExchangeService exchange = plugin.exchange();
        Crate crate = exchange.crate(crateId).orElse(null);
        CrateKey key = crate == null ? null : exchange.keyCost(crate).map(ExchangeService.KeyCost::key).orElse(null);
        List<Offer> offers = crate == null ? List.of() : exchange.offers(player, crate);
        int keys = key == null ? 0 : exchange.keyCount(player, key);

        List<Integer> slots = MenuLayout.contentSlots(MenuLayout.BIG_ROWS);
        PageLayout layout = new PageLayout(offers.size(), slots.size());
        this.page = layout.clamp(requestedPage);
        this.hasPrevious = layout.hasPrevious(page);
        this.hasNext = layout.hasNext(page);

        decorate();
        if (crate != null) {
            ItemStack banner = CratesMenu.crateIcon(m, crate, List.of());
            banner.editMeta(meta -> meta.setEnchantmentGlintOverride(true));
            getInventory().setItem(MenuLayout.BANNER_SLOT, banner);
        }

        int index = 0;
        for (Offer offer : offers.subList(layout.from(page), layout.to(page))) {
            int slot = slots.get(index++);
            ItemStack icon = displayCopy(Crates.previewItem(offer.reward()), Material.PAPER);
            if (offer.cost().isPresent()) {
                int cost = offer.cost().getAsInt();
                appendLore(icon, m.itemLines(MessageKey.EXCHANGE_REWARD_COST_LORE,
                    Messages.text("cost", cost), Messages.text("keys", keys),
                    Messages.text("chance", ChanceFormat.percent(offer.chance()))));
                choiceBySlot.put(slot, new Choice(Crates.rewardId(offer.reward()), cost));
            } else {
                appendLore(icon, m.itemLines(MessageKey.EXCHANGE_REWARD_UNAVAILABLE_LORE));
            }
            getInventory().setItem(slot, icon);
        }

        if (hasPrevious) {
            getInventory().setItem(MenuLayout.PREVIOUS_SLOT,
                button(Material.ARROW, m.itemText(MessageKey.EXCHANGE_PREVIOUS_NAME), List.of()));
        }
        if (hasNext) {
            getInventory().setItem(MenuLayout.NEXT_SLOT,
                button(Material.ARROW, m.itemText(MessageKey.EXCHANGE_NEXT_NAME), List.of()));
        }
        getInventory().setItem(MenuLayout.BACK_SLOT, button(Material.OAK_DOOR, m.itemText(MessageKey.EXCHANGE_BACK_NAME), List.of()));
        if (key != null) {
            ItemStack keyIcon = displayCopy(Crates.keyItem(key), Material.TRIPWIRE_HOOK);
            setName(keyIcon, m.itemText(MessageKey.EXCHANGE_KEYS_NAME));
            setLore(keyIcon, m.itemLines(MessageKey.EXCHANGE_KEYS_LORE,
                Messages.text("keys", keys), Messages.formatted("key", key.getDisplay().getName())));
            getInventory().setItem(MenuLayout.KEYS_SLOT, keyIcon);
        }
    }

    private static net.kyori.adventure.text.minimessage.tag.resolver.TagResolver crateName(CrateAgeGatePlugin plugin,
                                                                                          String crateId) {
        String name = plugin.exchange().crate(crateId).map(crate -> crate.getDisplay().getName()).orElse(crateId);
        return Messages.formatted("crate", name);
    }

    @Override
    public void click(Player player, int slot) {
        if (slot == MenuLayout.PREVIOUS_SLOT && hasPrevious) {
            plugin.openLater(player, () -> new RewardsMenu(plugin, player, crateId, page - 1));
        } else if (slot == MenuLayout.NEXT_SLOT && hasNext) {
            plugin.openLater(player, () -> new RewardsMenu(plugin, player, crateId, page + 1));
        } else if (slot == MenuLayout.BACK_SLOT) {
            plugin.openLater(player, () -> new CratesMenu(plugin, player, 0));
        } else if (choiceBySlot.containsKey(slot)) {
            Choice choice = choiceBySlot.get(slot);
            plugin.openLater(player, () -> new ConfirmMenu(plugin, player, crateId, choice.rewardId(), choice.cost(), page));
        }
    }
}
