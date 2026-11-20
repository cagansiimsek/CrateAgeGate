// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2026 CrateAgeGate contributors
package io.github.crateagegate.command;

import io.github.crateagegate.CrateAgeGatePlugin;
import io.github.crateagegate.exchange.CratesMenu;
import io.github.crateagegate.text.MessageKey;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

/** {@code /keyexchange}: opens the crate list of the key exchange. */
public final class ExchangeCommand implements CommandExecutor {

    private final CrateAgeGatePlugin plugin;

    public ExchangeCommand(CrateAgeGatePlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            plugin.messages().send(sender, MessageKey.PLAYERS_ONLY);
            return true;
        }
        if (!plugin.exchange().checkAccess(player)) {
            return true;
        }
        if (plugin.exchange().crates().isEmpty()) {
            plugin.messages().send(player, MessageKey.EXCHANGE_NO_CRATES);
            return true;
        }
        new CratesMenu(plugin, player, 0).open(player);
        return true;
    }
}
