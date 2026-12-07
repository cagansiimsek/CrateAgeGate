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
import io.github.crateagegate.core.Settings;
import io.github.crateagegate.crates.Crates;
import su.nightexpress.excellentcrates.api.crate.Crate;
import su.nightexpress.excellentcrates.api.crate.event.CratePipelinePreStartEvent;

/**
 * Stops crate openings of players who have not answered or answered "under 18". ExcellentCrates 7 starts every
 * opening (crate block, crate item, the open command) with {@link CratePipelinePreStartEvent}; previews are a
 * different action and never fire it, so they stay open for everyone. With {@code gate.crates: key-crates} only crates
 * that cost keys are stopped.
 */
public final class GateListener implements Listener {

    public static final String BYPASS_PERMISSION = "crateagegate.bypass";

    private final CrateAgeGatePlugin plugin;

    public GateListener(CrateAgeGatePlugin plugin) {
        this.plugin = plugin;
    }

    /** Whether the gate stops this opening now (gate on, crate in scope, no bypass, and not a loaded ADULT answer). */
    private boolean blocks(Player player, Crate crate) {
        Settings settings = plugin.settings();
        if (!settings.gateEnabled() || player.hasPermission(BYPASS_PERMISSION)) {
            return false;
        }
        if (settings.gateScope() == Settings.GateScope.KEY_CRATES && !Crates.costsKeys(crate)) {
            return false;
        }
        UUID id = player.getUniqueId();
        return !plugin.ages().isLoaded(id) || plugin.ages().status(id).orElse(null) != AgeStatus.ADULT;
    }

    /** Cancels again last, in case another plugin un-cancelled a blocked opening. No messages here. */
    @EventHandler(priority = EventPriority.HIGHEST)
    public void onCrateOpenFinal(CratePipelinePreStartEvent event) {
        if (!event.isCancelled() && blocks(event.getPlayer(), event.getCrate())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onCrateOpen(CratePipelinePreStartEvent event) {
        Player player = event.getPlayer();
        if (!blocks(player, event.getCrate())) {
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
