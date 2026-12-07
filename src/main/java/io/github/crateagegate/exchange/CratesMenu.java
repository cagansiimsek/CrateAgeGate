// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2026 CrateAgeGate contributors
package io.github.crateagegate.exchange;

import io.github.crateagegate.CrateAgeGatePlugin;
import io.github.crateagegate.core.MenuLayout;
import io.github.crateagegate.core.PageLayout;
import io.github.crateagegate.menu.Menu;
import io.github.crateagegate.text.MessageKey;
import io.github.crateagegate.text.Messages;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import io.github.crateagegate.crates.Crates;
import su.nightexpress.excellentcrates.api.crate.Crate;

/** Exchange menu 1: the crates. */
public final class CratesMenu extends Menu {

    static final int SIZE = MenuLayout.BIG_SIZE;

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
        List<Integer> slots = MenuLayout.contentSlots(MenuLayout.BIG_ROWS);
        PageLayout layout = new PageLayout(crates.size(), slots.size());
        this.page = layout.clamp(requestedPage);
        this.hasPrevious = layout.hasPrevious(page);
        this.hasNext = layout.hasNext(page);

        decorate();
        ItemStack banner = button(Material.BELL, m.itemText(MessageKey.EXCHANGE_BANNER_NAME),
            m.itemLines(MessageKey.EXCHANGE_BANNER_LORE));
        banner.editMeta(meta -> meta.setEnchantmentGlintOverride(true));
        getInventory().setItem(MenuLayout.BANNER_SLOT, banner);

        int index = 0;
        for (Crate crate : crates.subList(layout.from(page), layout.to(page))) {
            int slot = slots.get(index++);
            ExchangeService.Availability availability = exchange.availability(player, crate);
            boolean available = availability == ExchangeService.Availability.AVAILABLE;
            List<Component> status = m.itemLines(switch (availability) {
                case AVAILABLE -> MessageKey.EXCHANGE_CRATE_LORE;
                case COOLDOWN -> MessageKey.EXCHANGE_CRATE_COOLDOWN_LORE;
                default -> MessageKey.EXCHANGE_CRATE_UNAVAILABLE_LORE;
            }, Messages.text("rewards", Crates.rewardsOf(crate).size()));
            getInventory().setItem(slot, crateIcon(m, crate, status));
            if (available) {
                crateBySlot.put(slot, crate.idString());
            }
        }
        if (hasPrevious) {
            getInventory().setItem(MenuLayout.PREVIOUS_SLOT,
                button(Material.ARROW, m.itemText(MessageKey.EXCHANGE_PREVIOUS_NAME), new ArrayList<>()));
        }
        if (hasNext) {
            getInventory().setItem(MenuLayout.NEXT_SLOT,
                button(Material.ARROW, m.itemText(MessageKey.EXCHANGE_NEXT_NAME), new ArrayList<>()));
        }
    }

    /**
     * The icon of a crate: the material of its item, its own name and description, then the given lines.
     *
     * <p>The name is set here on purpose: the crate's item may carry no display name (the name lives in the crate's
     * display settings), so using it as it is could show a crate as a plain "Chest".
     */
    static ItemStack crateIcon(Messages m, Crate crate, List<Component> lines) {
        ItemStack icon = displayCopy(Crates.api().map(api -> api.getCratesAPI().items().createTaggedItem(crate)).orElse(null),
            Material.CHEST);
        setName(icon, m.itemText(MessageKey.EXCHANGE_CRATE_NAME, Messages.formatted("crate", crate.getDisplay().getName())));
        List<Component> lore = new ArrayList<>(m.formattedLines(crate.getDisplay().getLore()));
        if (!lore.isEmpty() && !lines.isEmpty()) {
            lore.add(Component.empty());
        }
        lore.addAll(lines);
        setLore(icon, lore);
        return icon;
    }

    @Override
    public void click(Player player, int slot) {
        if (slot == MenuLayout.PREVIOUS_SLOT && hasPrevious) {
            plugin.openLater(player, () -> new CratesMenu(plugin, player, page - 1));
        } else if (slot == MenuLayout.NEXT_SLOT && hasNext) {
            plugin.openLater(player, () -> new CratesMenu(plugin, player, page + 1));
        } else if (crateBySlot.containsKey(slot)) {
            String crateId = crateBySlot.get(slot);
            plugin.openLater(player, () -> new RewardsMenu(plugin, player, crateId, 0));
        }
    }
}
