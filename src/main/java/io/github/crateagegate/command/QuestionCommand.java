// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2026 CrateAgeGate contributors
package io.github.crateagegate.command;

import io.github.crateagegate.CrateAgeGatePlugin;
import io.github.crateagegate.text.MessageKey;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

/**
 * {@code /agequestion}: opens the age question for a player who has not answered yet. A way in for players whose menu
 * did not appear after a crate stopped them (seen on Bedrock through Geyser).
 */
public final class QuestionCommand implements CommandExecutor {

    private final CrateAgeGatePlugin plugin;

    public QuestionCommand(CrateAgeGatePlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            plugin.messages().send(sender, MessageKey.PLAYERS_ONLY);
            return true;
        }
        if (!plugin.ages().isLoaded(player.getUniqueId())) {
            plugin.messages().send(player, MessageKey.GATE_TRY_AGAIN);
            return true;
        }
        if (plugin.ages().status(player.getUniqueId()).isPresent()) {
            plugin.messages().send(player, MessageKey.GATE_ALREADY_ANSWERED);
            return true;
        }
        // Not inside an inventory event: a command may open the menu at once.
        plugin.gate().openQuestion(player);
        return true;
    }
}
