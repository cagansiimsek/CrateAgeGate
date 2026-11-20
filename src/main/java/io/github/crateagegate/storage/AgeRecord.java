// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2026 CrateAgeGate contributors
package io.github.crateagegate.storage;

import io.github.crateagegate.api.AgeStatus;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * One stored answer.
 *
 * @param playerId the player
 * @param status   the answer
 * @param setAt    when it was stored
 * @param setBy    {@link #SELF} when the player answered, otherwise the name of the staff member or console
 */
public record AgeRecord(UUID playerId, AgeStatus status, Instant setAt, String setBy) {

    public static final String SELF = "SELF";

    public AgeRecord {
        Objects.requireNonNull(playerId, "playerId");
        Objects.requireNonNull(status, "status");
        Objects.requireNonNull(setAt, "setAt");
        Objects.requireNonNull(setBy, "setBy");
    }
}
