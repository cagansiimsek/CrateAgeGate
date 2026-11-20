// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2026 CrateAgeGate contributors
package io.github.crateagegate.storage;

import io.github.crateagegate.api.AgeStatus;
import java.io.File;
import java.sql.SQLException;
import java.time.Instant;
import java.util.concurrent.ConcurrentHashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.function.BiConsumer;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.Plugin;

/**
 * Stored answers: an in-memory cache of online players in front of the SQLite store (one database thread). Every
 * database call runs on that thread; every result is applied to the cache on the main thread. The cache may be read
 * from any thread.
 */
public final class AgeService implements Listener {

    /** Result of a player's own answer. */
    public enum AnswerResult { SAVED, ALREADY_ANSWERED, NOT_LOADED, FAILED }

    private final Plugin plugin;
    private final Logger logger;
    private final File databaseFile;
    private final ExecutorService database;
    private AgeStore store;

    /**
     * Online players whose answer is loaded. No entry: not loaded. An entry with an empty answer: loaded, no answer.
     * Written on the main thread only; read from any thread.
     */
    private final Map<UUID, Loaded> cache = new ConcurrentHashMap<>();

    /** A loaded cache entry; {@code status} is empty when the player has not answered. */
    private record Loaded(Optional<AgeStatus> status) {
        static Loaded of(AgeStatus status) {
            return new Loaded(Optional.ofNullable(status));
        }
    }
    /** Players whose own answer is being saved. Main thread only. */
    private final Set<UUID> saving = new HashSet<>();

    public AgeService(Plugin plugin, File databaseFile) {
        this.plugin = plugin;
        this.logger = plugin.getLogger();
        this.databaseFile = databaseFile;
        this.database = Executors.newSingleThreadExecutor(runnable -> {
            Thread thread = new Thread(runnable, "CrateAgeGate-database");
            thread.setDaemon(true);
            return thread;
        });
    }

    /** Opens the database on the database thread. Calls queued after this wait for it. */
    public void start() {
        database.execute(() -> {
            try {
                Class.forName("org.sqlite.JDBC");
                store = new AgeStore("jdbc:sqlite:" + databaseFile.getAbsolutePath());
            } catch (ClassNotFoundException | SQLException e) {
                logger.log(Level.SEVERE, "The database " + databaseFile.getName() + " could not be opened. "
                    + "Crate openings stay closed for players without a loaded answer.", e);
            }
        });
    }

    /** Waits up to 10 seconds for queued database work, then closes the database. */
    public void shutdown() {
        database.execute(() -> {
            if (store != null) {
                try {
                    store.close();
                } catch (SQLException e) {
                    logger.log(Level.WARNING, "Closing the database failed.", e);
                }
                store = null;
            }
        });
        database.shutdown();
        try {
            if (!database.awaitTermination(10, TimeUnit.SECONDS)) {
                logger.warning("Database work did not finish within 10 seconds.");
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        cache.clear();
        saving.clear();
    }

    // ---- cache (read from any thread) ----

    public boolean isLoaded(UUID playerId) {
        return cache.containsKey(playerId);
    }

    /** The cached answer; empty when not loaded or not answered. Any thread. */
    public Optional<AgeStatus> status(UUID playerId) {
        Loaded loaded = cache.get(playerId);
        return loaded == null ? Optional.empty() : loaded.status();
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(PlayerJoinEvent event) {
        load(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent event) {
        cache.remove(event.getPlayer().getUniqueId());
        saving.remove(event.getPlayer().getUniqueId());
    }

    /** Loads a player's answer into the cache (join, plugin start). */
    public void load(Player player) {
        UUID id = player.getUniqueId();
        submit(() -> requireStore().find(id), (record, error) -> {
            if (error != null) {
                logger.log(Level.SEVERE, "Loading the answer of " + player.getName() + " (" + id + ") failed.", error);
                return;
            }
            if (Bukkit.getPlayer(id) != null) {
                cache.put(id, Loaded.of(record.map(AgeRecord::status).orElse(null)));
            }
        });
    }

    // ---- writes ----

    /**
     * Saves a player's own answer. Nothing is stored when they already have one. The cache changes only after the
     * database confirmed the write.
     */
    public void answer(Player player, AgeStatus status, BiConsumer<AnswerResult, AgeStatus> onDone) {
        UUID id = player.getUniqueId();
        if (!isLoaded(id)) {
            onDone.accept(AnswerResult.NOT_LOADED, null);
            return;
        }
        if (status(id).isPresent()) {
            onDone.accept(AnswerResult.ALREADY_ANSWERED, status(id).get());
            return;
        }
        if (!saving.add(id)) {
            return; // the first click is still being saved; it reports the result
        }
        AgeRecord record = new AgeRecord(id, status, Instant.now(), AgeRecord.SELF);
        submit(() -> requireStore().insertIfAbsent(record) ? Optional.<AgeRecord>empty() : requireStore().find(id),
            (existing, error) -> {
                saving.remove(id);
                if (error != null) {
                    logger.log(Level.SEVERE, "Saving the answer of " + player.getName() + " (" + id + ") failed; "
                        + "the answer is not treated as given.", error);
                    onDone.accept(AnswerResult.FAILED, null);
                    return;
                }
                boolean online = Bukkit.getPlayer(id) != null;
                if (existing.isPresent()) {
                    if (online) {
                        cache.put(id, Loaded.of(existing.get().status()));
                    }
                    onDone.accept(AnswerResult.ALREADY_ANSWERED, existing.get().status());
                    return;
                }
                if (online) {
                    cache.put(id, Loaded.of(status));
                }
                logger.info(player.getName() + " (" + id + ") answered the age question: " + status + ".");
                onDone.accept(AnswerResult.SAVED, status);
            });
    }

    /** Staff change: stores the answer for any known player, replacing an earlier one. */
    public CompletableFuture<Void> set(UUID playerId, AgeStatus status, String setBy) {
        AgeRecord record = new AgeRecord(playerId, status, Instant.now(), setBy);
        return run(() -> {
            requireStore().upsert(record);
            return null;
        }, ignored -> {
            if (Bukkit.getPlayer(playerId) != null) {
                cache.put(playerId, Loaded.of(status));
            }
        });
    }

    /** Staff change: removes the answer; the player is asked again. Completes with true when an answer existed. */
    public CompletableFuture<Boolean> reset(UUID playerId) {
        return run(() -> requireStore().delete(playerId), ignored -> {
            if (Bukkit.getPlayer(playerId) != null) {
                cache.put(playerId, Loaded.of(null));
            }
        });
    }

    /** Reads the stored answer of any known player from the database. */
    public CompletableFuture<Optional<AgeRecord>> lookup(UUID playerId) {
        return run(() -> requireStore().find(playerId), ignored -> { });
    }

    // ---- plumbing ----

    @FunctionalInterface
    private interface DatabaseCall<T> {
        T call() throws SQLException;
    }

    private AgeStore requireStore() throws SQLException {
        if (store == null) {
            throw new SQLException("The database is not open.");
        }
        return store;
    }

    /** Runs the call on the database thread and hands its result or error to the main thread. */
    private <T> void submit(DatabaseCall<T> call, BiConsumer<T, Throwable> onMain) {
        CompletableFuture.supplyAsync(() -> {
            try {
                return call.call();
            } catch (SQLException e) {
                throw new DatabaseException(e);
            }
        }, database).whenComplete((value, error) -> {
            Throwable cause = error == null ? null : unwrap(error);
            if (!plugin.isEnabled()) {
                return;
            }
            Bukkit.getScheduler().runTask(plugin, () -> onMain.accept(value, cause));
        });
    }

    /** Like {@link #submit} but as a future completed on the main thread, after {@code applyOnMain} ran on success. */
    private <T> CompletableFuture<T> run(DatabaseCall<T> call, java.util.function.Consumer<T> applyOnMain) {
        CompletableFuture<T> result = new CompletableFuture<>();
        submit(call, (value, error) -> {
            if (error != null) {
                result.completeExceptionally(error);
                return;
            }
            applyOnMain.accept(value);
            result.complete(value);
        });
        return result;
    }

    private static Throwable unwrap(Throwable error) {
        Throwable current = error;
        while ((current instanceof java.util.concurrent.CompletionException || current instanceof DatabaseException)
            && current.getCause() != null) {
            current = current.getCause();
        }
        return current;
    }

    private static final class DatabaseException extends RuntimeException {
        DatabaseException(SQLException cause) {
            super(cause);
        }
    }
}
