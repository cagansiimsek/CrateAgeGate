// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2026 CrateAgeGate contributors
package io.github.crateagegate;

import io.github.crateagegate.api.AgeStatus;
import io.github.crateagegate.api.CrateAgeGateApi;
import io.github.crateagegate.command.AdminCommand;
import io.github.crateagegate.command.ExchangeCommand;
import io.github.crateagegate.core.Settings;
import io.github.crateagegate.exchange.ExchangeService;
import io.github.crateagegate.gate.GateListener;
import io.github.crateagegate.menu.Menu;
import io.github.crateagegate.menu.MenuListener;
import io.github.crateagegate.storage.AgeService;
import io.github.crateagegate.text.Messages;
import java.io.File;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;
import org.bukkit.command.PluginCommand;
import org.bukkit.entity.Player;
import org.bukkit.plugin.ServicePriority;
import org.bukkit.plugin.java.JavaPlugin;

/** Plugin entry point: wires the parts together. */
public final class CrateAgeGatePlugin extends JavaPlugin {

    private volatile Settings settings = Settings.defaults();
    private Messages messages;
    private AgeService ages;
    private GateListener gate;
    private ExchangeService exchange;
    private CrateAgeGateApi api;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        if (!new File(getDataFolder(), Messages.FILE).exists()) {
            saveResource(Messages.FILE, false);
        }
        loadTexts();

        ages = new AgeService(this, new File(getDataFolder(), "data.db"));
        ages.start();
        gate = new GateListener(this);
        exchange = new ExchangeService(this);

        getServer().getPluginManager().registerEvents(ages, this);
        getServer().getPluginManager().registerEvents(gate, this);
        getServer().getPluginManager().registerEvents(new MenuListener(), this);
        // ExcellentCrates 7.3 lets a batch opening of crate items pay more times than items are held: cap it.
        io.github.crateagegate.crates.Crates.api().ifPresentOrElse(crates -> {
            try {
                io.github.crateagegate.batch.ItemBatchLimit.register(this, crates.getCratesAPI().pipeline(),
                    crates.getCratesAPI().items());
            } catch (RuntimeException | LinkageError e) {
                getLogger().log(java.util.logging.Level.SEVERE, "Could not limit batch openings of crate items to the"
                    + " items held. Set max_batch_size: 1 in ExcellentCrates' crates.batch.yml until this works.", e);
            }
        }, () -> getLogger().warning("ExcellentCrates API not found: batch openings of crate items are NOT limited."));

        AdminCommand admin = new AdminCommand(this);
        PluginCommand adminCommand = Objects.requireNonNull(getCommand("crateagegate"));
        adminCommand.setExecutor(admin);
        adminCommand.setTabCompleter(admin);
        Objects.requireNonNull(getCommand("keyexchange")).setExecutor(new ExchangeCommand(this));
        Objects.requireNonNull(getCommand("agequestion")).setExecutor(new io.github.crateagegate.command.QuestionCommand(this));

        api = new CrateAgeGateApi() {
            @Override
            public Optional<AgeStatus> status(UUID playerId) {
                return ages.status(playerId);
            }

            @Override
            public void openQuestion(Player player) {
                gate.openQuestion(player);
            }
        };
        getServer().getServicesManager().register(CrateAgeGateApi.class, api, this, ServicePriority.Normal);

        // Players already online (plugin started late or reloaded): load their answers.
        getServer().getOnlinePlayers().forEach(ages::load);
    }

    @Override
    public void onDisable() {
        MenuListener.closeAll();
        getServer().getServicesManager().unregisterAll(this);
        if (ages != null) {
            ages.shutdown();
        }
    }

    /** Reloads config.yml and messages.yml; closes open menus so none shows old prices. */
    public void reload() {
        MenuListener.closeAll();
        reloadConfig();
        loadTexts();
    }

    private void loadTexts() {
        Map<String, Object> values = getConfig().getValues(true);
        List<String> problems = new ArrayList<>();
        settings = Settings.parse(values, problems);
        problems.forEach(getLogger()::warning);
        try (InputStream defaults = Objects.requireNonNull(getResource(Messages.FILE), "bundled messages.yml")) {
            messages = Messages.load(new File(getDataFolder(), Messages.FILE), defaults, getLogger());
        } catch (java.io.IOException e) {
            throw new IllegalStateException("Reading the bundled messages.yml failed", e);
        }
    }

    /** Opens a menu one tick later (never inside a click event), if the player is still online. */
    public void openLater(Player player, Supplier<? extends Menu> menu) {
        getServer().getScheduler().runTask(this, () -> {
            if (player.isOnline()) {
                menu.get().open(player);
            }
        });
    }

    public Settings settings() {
        return settings;
    }

    public Messages messages() {
        return messages;
    }

    public AgeService ages() {
        return ages;
    }

    public GateListener gate() {
        return gate;
    }

    public ExchangeService exchange() {
        return exchange;
    }
}
