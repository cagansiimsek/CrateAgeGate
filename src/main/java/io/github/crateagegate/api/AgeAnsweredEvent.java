// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2026 CrateAgeGate contributors
package io.github.crateagegate.api;

import org.bukkit.entity.Player;
import org.bukkit.event.HandlerList;
import org.bukkit.event.player.PlayerEvent;

/**
 * Fired on the main thread after a player answered the age question themselves and the answer was saved.
 * Not fired for changes made by staff commands, and not fired when the player left the server before the save
 * finished (the answer is stored all the same). Not cancellable: the answer is already stored.
 */
public final class AgeAnsweredEvent extends PlayerEvent {

    private static final HandlerList HANDLERS = new HandlerList();

    private final AgeStatus status;

    public AgeAnsweredEvent(Player player, AgeStatus status) {
        super(player);
        this.status = status;
    }

    public AgeStatus getStatus() {
        return status;
    }

    @Override
    public HandlerList getHandlers() {
        return HANDLERS;
    }

    public static HandlerList getHandlerList() {
        return HANDLERS;
    }
}
