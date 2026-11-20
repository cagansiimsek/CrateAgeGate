// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2026 CrateAgeGate contributors
package io.github.crateagegate.exchange;

import io.github.crateagegate.CrateAgeGatePlugin;
import io.github.crateagegate.core.PageLayout;
import io.github.crateagegate.menu.Menu;
import io.github.crateagegate.text.MessageKey;
import io.github.crateagegate.text.Messages;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import su.nightexpress.excellentcrates.crate.impl.Crate;

/** Exchange menu 1: the crates. */
public final class CratesMenu extends Menu {

    static final int SIZE = 54;
    static final int PAGE_SIZE = 45;
    static final int PREVIOUS_SLOT = 45;
    static final int NEXT_SLOT = 53;

    private final CrateAgeGatePlugin plugin;
    private final int page;
    private final boolean hasPrevious;
    private final boolean hasNext;
    private final Map<Integer, String> crateBySlot = new HashMap<>();

    public CratesMenu(CrateAgeGatePlugin plugin, Player player, int requestedPage) {
        super(SIZE, plugin.messages().component(MessageKey.EXCHANGE_CRATES_TITLE));
        this.plugin = plugin;
        Messages m = plugin.messages();
        ExchangeService exchange = plugin.exchange();
        List<Crate> crates = exchange.crates();
        PageLayout layout = new PageLayout(crates.size(), PAGE_SIZE);
        this.page = layout.clamp(requestedPage);
        this.hasPrevious = layout.hasPrevious(page);
        this.hasNext = layout.hasNext(page);

        int slot = 0;
        for (Crate crate : crates.subList(layout.from(page), layout.to(page))) {
            ItemStack icon = displayCopy(crate.getItemStack(), Material.CHEST);
            ExchangeService.Availability availability = exchange.availability(player, crate);
            boolean available = availability == ExchangeService.Availability.AVAILABLE;
            appendLore(icon, m.itemLines(switch (availability) {
                case AVAILABLE -> MessageKey.EXCHANGE_CRATE_LORE;
                case COOLDOWN -> MessageKey.EXCHANGE_CRATE_COOLDOWN_LORE;
                default -> MessageKey.EXCHANGE_CRATE_UNAVAILABLE_LORE;
            }));
            getInventory().setItem(slot, icon);
            if (available) {
                crateBySlot.put(slot, crate.getId());
            }
            slot++;
        }
        if (hasPrevious) {
            getInventory().setItem(PREVIOUS_SLOT, button(Material.ARROW, m.itemText(MessageKey.EXCHANGE_PREVIOUS_NAME), new ArrayList<>()));
        }
        if (hasNext) {
            getInventory().setItem(NEXT_SLOT, button(Material.ARROW, m.itemText(MessageKey.EXCHANGE_NEXT_NAME), new ArrayList<>()));
        }
    }

    @Override
    public void click(Player player, int slot) {
        if (slot == PREVIOUS_SLOT && hasPrevious) {
            plugin.openLater(player, () -> new CratesMenu(plugin, player, page - 1));
        } else if (slot == NEXT_SLOT && hasNext) {
            plugin.openLater(player, () -> new CratesMenu(plugin, player, page + 1));
        } else if (crateBySlot.containsKey(slot)) {
            String crateId = crateBySlot.get(slot);
            plugin.openLater(player, () -> new RewardsMenu(plugin, player, crateId, 0));
        }
    }
}
