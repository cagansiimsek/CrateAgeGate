// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2026 CrateAgeGate contributors
package io.github.crateagegate.text;

import java.io.File;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.logging.Logger;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.YamlConfiguration;

/** The texts of {@code messages.yml} (MiniMessage). A missing or wrong entry keeps the bundled English default. */
public final class Messages {

    public static final String FILE = "messages.yml";

    private final MiniMessage miniMessage = MiniMessage.miniMessage();
    private final Map<MessageKey, String> lines = new EnumMap<>(MessageKey.class);
    private final Map<MessageKey, List<String>> lists = new EnumMap<>(MessageKey.class);

    private Messages() {
    }

    /**
     * @param file     the server's {@code messages.yml}
     * @param defaults the bundled {@code messages.yml}
     */
    public static Messages load(File file, InputStream defaults, Logger logger) {
        YamlConfiguration fallback = YamlConfiguration.loadConfiguration(new InputStreamReader(defaults, StandardCharsets.UTF_8));
        YamlConfiguration user = YamlConfiguration.loadConfiguration(file);
        Messages messages = new Messages();
        for (MessageKey key : MessageKey.values()) {
            String path = key.path();
            if (key.isList()) {
                if (user.isList(path)) {
                    messages.lists.put(key, List.copyOf(user.getStringList(path)));
                } else {
                    report(logger, user, path, "a list of lines");
                    messages.lists.put(key, List.copyOf(fallback.getStringList(path)));
                }
            } else {
                if (user.isString(path)) {
                    messages.lines.put(key, user.getString(path));
                } else {
                    report(logger, user, path, "a text line");
                    messages.lines.put(key, fallback.getString(path, path));
                }
            }
        }
        return messages;
    }

    private static void report(Logger logger, YamlConfiguration user, String path, String expected) {
        Object value = user.get(path);
        if (value == null) {
            logger.warning(FILE + ": " + path + " is missing; the default text is used.");
        } else {
            logger.warning(FILE + ": " + path + " = '" + value + "' is not valid (expected " + expected + "); the default text is used.");
        }
    }

    /** A placeholder whose value is shown as plain text (player input, player names). */
    public static TagResolver text(String name, Object value) {
        return Placeholder.unparsed(name, String.valueOf(value));
    }

    /** A placeholder whose value may carry MiniMessage formatting (crate and reward names set by the server owner). */
    public static TagResolver formatted(String name, String value) {
        return Placeholder.parsed(name, value == null ? "" : value);
    }

    public Component component(MessageKey key, TagResolver... resolvers) {
        return parse(lines.getOrDefault(key, key.path()), resolvers);
    }

    /** A text for an item name or lore line: not italic unless the text says so. */
    public Component itemText(MessageKey key, TagResolver... resolvers) {
        return component(key, resolvers).decorationIfAbsent(TextDecoration.ITALIC, TextDecoration.State.FALSE);
    }

    /** The lines of a list key, for item lore. */
    public List<Component> itemLines(MessageKey key, TagResolver... resolvers) {
        List<Component> result = new ArrayList<>();
        for (String line : lists.getOrDefault(key, List.of())) {
            result.add(parse(line, resolvers).decorationIfAbsent(TextDecoration.ITALIC, TextDecoration.State.FALSE));
        }
        return result;
    }

    /** Lore lines written by the server owner (for example a crate description), formatted and not italic. */
    public List<Component> formattedLines(List<String> texts) {
        List<Component> result = new ArrayList<>();
        if (texts != null) {
            for (String line : texts) {
                result.add(miniMessage.deserialize(line == null ? "" : line)
                    .decorationIfAbsent(TextDecoration.ITALIC, TextDecoration.State.FALSE));
            }
        }
        return result;
    }

    /** Sends a message; an empty text sends nothing, so a server owner can switch a line off. */
    public void send(CommandSender to, MessageKey key, TagResolver... resolvers) {
        if (key.isList()) {
            for (String line : lists.getOrDefault(key, List.of())) {
                to.sendMessage(parse(line, resolvers));
            }
            return;
        }
        String text = lines.getOrDefault(key, key.path());
        if (!text.isEmpty()) {
            to.sendMessage(parse(text, resolvers));
        }
    }

    /** The plain text of a key (no formatting), for example a status word inside another message. */
    public String raw(MessageKey key) {
        return lines.getOrDefault(key, key.path());
    }

    private Component parse(String text, TagResolver... resolvers) {
        TagResolver prefix = Placeholder.parsed("prefix", lines.getOrDefault(MessageKey.PREFIX, ""));
        return miniMessage.deserialize(text, TagResolver.resolver(TagResolver.resolver(resolvers), prefix));
    }
}
