// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2026 CrateAgeGate contributors
package io.github.crateagegate.gate;

import io.github.crateagegate.CrateAgeGatePlugin;
import io.github.crateagegate.api.AgeStatus;
import io.github.crateagegate.text.MessageKey;
import java.util.Optional;
import java.util.UUID;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import su.nightexpress.excellentcrates.api.event.CrateOpenEvent;

/**
 * Stops crate openings of players who have not answered or answered "under 18". Previews are a different action
 * in ExcellentCrates and never fire this event, so they stay open for everyone.
 */
public final class GateListener implements Listener {

    public static final String BYPASS_PERMISSION = "crateagegate.bypass";

    private final CrateAgeGatePlugin plugin;

    public GateListener(CrateAgeGatePlugin plugin) {
        this.plugin = plugin;
    }

    /** Whether the gate stops this player's opening now (gate on, no bypass, and not a loaded ADULT answer). */
    private boolean blocks(Player player) {
        if (!plugin.settings().gateEnabled() || player.hasPermission(BYPASS_PERMISSION)) {
            return false;
        }
        UUID id = player.getUniqueId();
        return !plugin.ages().isLoaded(id) || plugin.ages().status(id).orElse(null) != AgeStatus.ADULT;
    }

    /** Cancels again last, in case another plugin un-cancelled a blocked opening. No messages here. */
    @EventHandler(priority = EventPriority.HIGHEST)
    public void onCrateOpenFinal(CrateOpenEvent event) {
        if (!event.isCancelled() && blocks(event.getPlayer())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onCrateOpen(CrateOpenEvent event) {
        Player player = event.getPlayer();
        if (!blocks(player)) {
            return;
        }
        event.setCancelled(true);
        UUID id = player.getUniqueId();
        if (!plugin.ages().isLoaded(id)) {
            plugin.messages().send(player, MessageKey.GATE_TRY_AGAIN);
            return;
        }
        Optional<AgeStatus> status = plugin.ages().status(id);
        if (status.isPresent()) { // MINOR (an ADULT answer is not blocked)
            plugin.messages().send(player, MessageKey.GATE_MINOR);
            return;
        }
        // The event can fire inside a click in an ExcellentCrates menu, and the crate pushes the player back right after:
        // open the menu a few ticks later (Bedrock players may not see a menu opened while they move) and offer a link.
        plugin.messages().send(player, MessageKey.GATE_QUESTION_LINK);
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> openQuestion(player), plugin.settings().questionDelay());
    }

    /** Opens the question menu unless the player already answered or is offline. */
    public void openQuestion(Player player) {
        if (!player.isOnline() || plugin.ages().status(player.getUniqueId()).isPresent()) {
            return;
        }
        if (!plugin.ages().isLoaded(player.getUniqueId())) {
            plugin.messages().send(player, MessageKey.GATE_TRY_AGAIN);
            return;
        }
        if (player.getOpenInventory().getTopInventory().getHolder(false) instanceof QuestionMenu) {
            return;
        }
        new QuestionMenu(plugin).open(player);
    }
}
