// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2026 CrateAgeGate contributors
package io.github.crateagegate.storage;

import io.github.crateagegate.api.AgeStatus;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/**
 * The SQLite table of answers. Not thread-safe: the plugin calls it from one database thread only, never from the
 * main thread.
 */
public final class AgeStore implements AutoCloseable {

    private final Connection connection;

    /**
     * Opens (and creates when missing) the database.
     *
     * @param jdbcUrl for example {@code jdbc:sqlite:/path/to/data.db}
     */
    public AgeStore(String jdbcUrl) throws SQLException {
        this.connection = DriverManager.getConnection(jdbcUrl);
        try (Statement statement = connection.createStatement()) {
            statement.executeUpdate("""
                CREATE TABLE IF NOT EXISTS age_status (
                    player_uuid TEXT PRIMARY KEY NOT NULL,
                    status      TEXT NOT NULL,
                    set_at      INTEGER NOT NULL,
                    set_by      TEXT NOT NULL
                )""");
        } catch (SQLException e) {
            connection.close();
            throw e;
        }
    }

    public Optional<AgeRecord> find(UUID playerId) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
            "SELECT status, set_at, set_by FROM age_status WHERE player_uuid = ?")) {
            statement.setString(1, playerId.toString());
            try (ResultSet rows = statement.executeQuery()) {
                if (!rows.next()) {
                    return Optional.empty();
                }
                AgeStatus status = AgeStatus.valueOf(rows.getString(1));
                return Optional.of(new AgeRecord(playerId, status, Instant.ofEpochMilli(rows.getLong(2)), rows.getString(3)));
            }
        }
    }

    /**
     * Stores the record only when the player has no answer yet (a player's own answer never overwrites one).
     *
     * @return true when stored, false when an answer already existed
     */
    public boolean insertIfAbsent(AgeRecord record) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
            "INSERT INTO age_status (player_uuid, status, set_at, set_by) VALUES (?, ?, ?, ?) "
                + "ON CONFLICT(player_uuid) DO NOTHING")) {
            bind(statement, record);
            return statement.executeUpdate() == 1;
        }
    }

    /** Stores the record, replacing any earlier answer (staff changes). */
    public void upsert(AgeRecord record) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
            "INSERT INTO age_status (player_uuid, status, set_at, set_by) VALUES (?, ?, ?, ?) "
                + "ON CONFLICT(player_uuid) DO UPDATE SET status = excluded.status, set_at = excluded.set_at, "
                + "set_by = excluded.set_by")) {
            bind(statement, record);
            statement.executeUpdate();
        }
    }

    /** @return true when an answer was removed */
    public boolean delete(UUID playerId) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("DELETE FROM age_status WHERE player_uuid = ?")) {
            statement.setString(1, playerId.toString());
            return statement.executeUpdate() > 0;
        }
    }

    @Override
    public void close() throws SQLException {
        connection.close();
    }

    private static void bind(PreparedStatement statement, AgeRecord record) throws SQLException {
        statement.setString(1, record.playerId().toString());
        statement.setString(2, record.status().name());
        statement.setLong(3, record.setAt().toEpochMilli());
        statement.setString(4, record.setBy());
    }
}
