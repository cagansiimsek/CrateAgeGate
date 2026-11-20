// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2026 CrateAgeGate contributors
package io.github.crateagegate.storage;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.crateagegate.api.AgeStatus;
import java.nio.file.Path;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class AgeStoreTest {

    @TempDir
    Path folder;

    private AgeStore open() throws Exception {
        return new AgeStore("jdbc:sqlite:" + folder.resolve("data.db").toAbsolutePath());
    }

    @Test
    void unknownPlayerHasNoAnswer() throws Exception {
        try (AgeStore store = open()) {
            assertEquals(Optional.empty(), store.find(UUID.randomUUID()));
        }
    }

    @Test
    void ownAnswerIsStoredOnceAndNeverOverwritten() throws Exception {
        UUID id = UUID.randomUUID();
        Instant when = Instant.ofEpochMilli(1_000_000L);
        try (AgeStore store = open()) {
            assertTrue(store.insertIfAbsent(new AgeRecord(id, AgeStatus.MINOR, when, AgeRecord.SELF)));
            assertFalse(store.insertIfAbsent(new AgeRecord(id, AgeStatus.ADULT, when, AgeRecord.SELF)));
            assertEquals(Optional.of(new AgeRecord(id, AgeStatus.MINOR, when, AgeRecord.SELF)), store.find(id));
        }
    }

    @Test
    void staffChangeReplacesTheAnswerAndSurvivesReopening() throws Exception {
        UUID id = UUID.randomUUID();
        try (AgeStore store = open()) {
            store.insertIfAbsent(new AgeRecord(id, AgeStatus.MINOR, Instant.ofEpochMilli(1), AgeRecord.SELF));
            store.upsert(new AgeRecord(id, AgeStatus.ADULT, Instant.ofEpochMilli(2), "Moderator"));
        }
        try (AgeStore store = open()) {
            assertEquals(Optional.of(new AgeRecord(id, AgeStatus.ADULT, Instant.ofEpochMilli(2), "Moderator")), store.find(id));
        }
    }

    @Test
    void resetRemovesTheAnswer() throws Exception {
        UUID id = UUID.randomUUID();
        try (AgeStore store = open()) {
            store.upsert(new AgeRecord(id, AgeStatus.ADULT, Instant.ofEpochMilli(5), "CONSOLE"));
            assertTrue(store.delete(id));
            assertFalse(store.delete(id));
            assertEquals(Optional.empty(), store.find(id));
            assertTrue(store.insertIfAbsent(new AgeRecord(id, AgeStatus.MINOR, Instant.ofEpochMilli(6), AgeRecord.SELF)));
        }
    }
}
