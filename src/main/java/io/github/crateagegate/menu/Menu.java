// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2026 CrateAgeGate contributors
package io.github.crateagegate.menu;

import java.util.List;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataContainer;

/**
 * A plain chest menu (works for Bedrock players too). Every click and drag while it is open is cancelled by
 * {@link MenuListener}; buttons are recognised by slot number only.
 */
public abstract class Menu implements InventoryHolder {

    private final Inventory inventory;

    protected Menu(int size, Component title) {
        this.inventory = Bukkit.createInventory(this, size, title);
    }

    @Override
    public Inventory getInventory() {
        return inventory;
    }

    public void open(Player player) {
        player.openInventory(inventory);
    }

    /** A click on a slot of this menu (top inventory). The event is already cancelled. */
    public abstract void click(Player player, int slot);

    protected static ItemStack button(Material material, Component name, List<Component> lore) {
        ItemStack item = new ItemStack(material);
        item.editMeta(meta -> {
            meta.displayName(name);
            meta.lore(lore.isEmpty() ? null : lore);
        });
        return item;
    }

    /**
     * A copy of an item for display only: amount 1 and no plugin data, so the icon can never act as the real item
     * (for example a crate or key).
     */
    protected static ItemStack displayCopy(ItemStack original, Material fallback) {
        ItemStack item = original == null || original.getType().isAir() ? new ItemStack(fallback) : original.clone();
        item.setAmount(1);
        item.editMeta(meta -> {
            PersistentDataContainer data = meta.getPersistentDataContainer();
            for (NamespacedKey key : List.copyOf(data.getKeys())) {
                data.remove(key);
            }
        });
        return item;
    }

    /** Adds lines under an item's existing lore. */
    protected static void appendLore(ItemStack item, List<Component> lines) {
        if (lines.isEmpty()) {
            return;
        }
        item.editMeta(meta -> {
            List<Component> lore = meta.hasLore() && meta.lore() != null ? new java.util.ArrayList<>(meta.lore())
                : new java.util.ArrayList<>();
            lore.addAll(lines);
            meta.lore(lore);
        });
    }

    protected static void setName(ItemStack item, Component name) {
        item.editMeta((ItemMeta meta) -> meta.displayName(name));
    }
}
