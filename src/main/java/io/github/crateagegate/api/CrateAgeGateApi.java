// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2026 CrateAgeGate contributors
package io.github.crateagegate.api;

import java.util.Optional;
import java.util.UUID;
import org.bukkit.entity.Player;

/**
 * The service other plugins can use. Get it on the main thread with
 * {@code Bukkit.getServicesManager().load(CrateAgeGateApi.class)}.
 */
public interface CrateAgeGateApi {

    /**
     * The stored answer of an online player, read from the in-memory cache only (never waits on the database).
     * Empty when the player has not answered yet, is offline, or their answer is still loading. May be called from any
     * thread.
     */
    Optional<AgeStatus> status(UUID playerId);

    /**
     * Opens the age question menu for the player. Does nothing when the player already has an answer.
     * Main thread only. Listen to {@link AgeAnsweredEvent} for the result.
     */
    void openQuestion(Player player);
}
