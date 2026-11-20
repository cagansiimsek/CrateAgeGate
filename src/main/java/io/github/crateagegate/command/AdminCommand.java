// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2026 CrateAgeGate contributors
package io.github.crateagegate.command;

import io.github.crateagegate.CrateAgeGatePlugin;
import io.github.crateagegate.api.AgeStatus;
import io.github.crateagegate.storage.AgeRecord;
import io.github.crateagegate.text.MessageKey;
import io.github.crateagegate.text.Messages;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.logging.Level;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.ProxiedCommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;

/** {@code /crateagegate info|set|reset|reload}: staff only. */
public final class AdminCommand implements TabExecutor {

    public static final String PERMISSION = "crateagegate.admin";
    private static final DateTimeFormatter WHEN = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm", Locale.ROOT)
        .withZone(ZoneId.systemDefault());

    private final CrateAgeGatePlugin plugin;

    public AdminCommand(CrateAgeGatePlugin plugin) {
        this.plugin = plugin;
    }

    private record Target(UUID id, String name) {
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        Messages m = plugin.messages();
        if (!sender.hasPermission(PERMISSION)) {
            m.send(sender, MessageKey.NO_PERMISSION);
            return true;
        }
        String sub = args.length == 0 ? "" : args[0].toLowerCase(Locale.ROOT);
        switch (sub) {
            case "reload" -> {
                if (args.length != 1) {
                    break;
                }
                plugin.reload();
                plugin.getLogger().info(sender.getName() + " reloaded config.yml and messages.yml.");
                m.send(sender, MessageKey.ADMIN_RELOADED);
                return true;
            }
            case "info" -> {
                if (args.length != 2) {
                    break;
                }
                Target target = resolve(sender, args[1]);
                if (target != null) {
                    info(sender, target);
                }
                return true;
            }
            case "set" -> {
                AgeStatus status = args.length == 3 ? parseStatus(args[2]) : null;
                if (status == null) {
                    break;
                }
                Target target = resolve(sender, args[1]);
                if (target != null && !isOwn(sender, target)) {
                    set(sender, target, status);
                }
                return true;
            }
            case "reset" -> {
                if (args.length != 2) {
                    break;
                }
                Target target = resolve(sender, args[1]);
                if (target != null && !isOwn(sender, target)) {
                    reset(sender, target);
                }
                return true;
            }
            default -> {
            }
        }
        m.send(sender, MessageKey.ADMIN_USAGE);
        return true;
    }

    private void info(CommandSender sender, Target target) {
        plugin.ages().lookup(target.id()).whenComplete((record, error) -> {
            if (error != null) {
                databaseError(sender, "Reading the answer of " + target.name() + " (" + target.id() + ") failed.", error);
                return;
            }
            if (record.isEmpty()) {
                plugin.messages().send(sender, MessageKey.ADMIN_INFO_NONE, Messages.text("player", target.name()));
                return;
            }
            AgeRecord r = record.get();
            plugin.messages().send(sender, MessageKey.ADMIN_INFO, Messages.text("player", target.name()),
                Messages.text("status", statusWord(r.status())), Messages.text("when", WHEN.format(r.setAt())),
                Messages.text("by", r.setBy()));
        });
    }

    private void set(CommandSender sender, Target target, AgeStatus status) {
        plugin.ages().set(target.id(), status, sender.getName()).whenComplete((ignored, error) -> {
            if (error != null) {
                databaseError(sender, "Setting the answer of " + target.name() + " (" + target.id() + ") failed.", error);
                return;
            }
            plugin.getLogger().info(sender.getName() + " set the answer of " + target.name() + " (" + target.id() + ") to "
                + status + ".");
            plugin.messages().send(sender, MessageKey.ADMIN_SET, Messages.text("player", target.name()),
                Messages.text("status", statusWord(status)));
        });
    }

    private void reset(CommandSender sender, Target target) {
        plugin.ages().reset(target.id()).whenComplete((existed, error) -> {
            if (error != null) {
                databaseError(sender, "Removing the answer of " + target.name() + " (" + target.id() + ") failed.", error);
                return;
            }
            if (!existed) {
                plugin.messages().send(sender, MessageKey.ADMIN_RESET_NONE, Messages.text("player", target.name()));
                return;
            }
            plugin.getLogger().info(sender.getName() + " removed the answer of " + target.name() + " (" + target.id()
                + "); they will be asked again.");
            plugin.messages().send(sender, MessageKey.ADMIN_RESET, Messages.text("player", target.name()));
        });
    }

    private void databaseError(CommandSender sender, String what, Throwable error) {
        plugin.getLogger().log(Level.SEVERE, what, error);
        plugin.messages().send(sender, MessageKey.ADMIN_DATABASE_ERROR);
    }

    /** Online player by exact name, otherwise a player the server has seen before (no web lookup). */
    private Target resolve(CommandSender sender, String name) {
        Player online = plugin.getServer().getPlayerExact(name);
        if (online != null) {
            return new Target(online.getUniqueId(), online.getName());
        }
        OfflinePlayer known = plugin.getServer().getOfflinePlayerIfCached(name);
        if (known == null) {
            plugin.messages().send(sender, MessageKey.ADMIN_UNKNOWN_PLAYER, Messages.text("player", name));
            return null;
        }
        return new Target(known.getUniqueId(), known.getName() == null ? name : known.getName());
    }

    /**
     * A player can never change their own stored answer, not even with the staff permission and not through
     * {@code /execute as} (both sides of a proxied sender are checked). Console and command blocks are never "own".
     */
    private boolean isOwn(CommandSender sender, Target target) {
        if (involvesPlayer(sender, target.id(), 0)) {
            plugin.messages().send(sender, MessageKey.ADMIN_OWN_ANSWER);
            return true;
        }
        return false;
    }

    private static boolean involvesPlayer(CommandSender sender, UUID playerId, int depth) {
        if (sender instanceof Player player) {
            return player.getUniqueId().equals(playerId);
        }
        if (sender instanceof ProxiedCommandSender proxied && depth < 8) {
            return involvesPlayer(proxied.getCaller(), playerId, depth + 1)
                || involvesPlayer(proxied.getCallee(), playerId, depth + 1);
        }
        return false;
    }

    private static AgeStatus parseStatus(String text) {
        return switch (text.toLowerCase(Locale.ROOT)) {
            case "adult" -> AgeStatus.ADULT;
            case "minor" -> AgeStatus.MINOR;
            default -> null;
        };
    }

    private String statusWord(AgeStatus status) {
        return plugin.messages().raw(status == AgeStatus.ADULT ? MessageKey.STATUS_ADULT : MessageKey.STATUS_MINOR);
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        List<String> options = new ArrayList<>();
        if (!sender.hasPermission(PERMISSION)) {
            return options;
        }
        if (args.length == 1) {
            options.addAll(List.of("info", "set", "reset", "reload"));
        } else if (args.length == 2 && !args[0].equalsIgnoreCase("reload")) {
            plugin.getServer().getOnlinePlayers().forEach(p -> options.add(p.getName()));
        } else if (args.length == 3 && args[0].equalsIgnoreCase("set")) {
            options.addAll(List.of("adult", "minor"));
        }
        String typed = args.length == 0 ? "" : args[args.length - 1].toLowerCase(Locale.ROOT);
        options.removeIf(option -> !option.toLowerCase(Locale.ROOT).startsWith(typed));
        return options;
    }
}
