// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2026 CrateAgeGate contributors
package io.github.crateagegate.api;

/** The stored answer to the age question. A player without a stored answer has no status at all. */
public enum AgeStatus {
    /** The player said they are 18 or older. Crates open normally. */
    ADULT,
    /** The player said they are under 18. Crates stay closed; the key exchange is offered instead. */
    MINOR
}
