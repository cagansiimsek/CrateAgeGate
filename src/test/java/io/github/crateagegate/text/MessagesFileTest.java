// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2026 CrateAgeGate contributors
package io.github.crateagegate.text;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

class MessagesFileTest {

    private static YamlConfiguration bundled() {
        return YamlConfiguration.loadConfiguration(new InputStreamReader(
            Objects.requireNonNull(MessagesFileTest.class.getResourceAsStream("/messages.yml")), StandardCharsets.UTF_8));
    }

    @Test
    void bundledFileHoldsExactlyTheKeysOfTheCode() {
        YamlConfiguration yaml = bundled();
        Set<String> leaves = yaml.getKeys(true).stream()
            .filter(path -> !(yaml.get(path) instanceof ConfigurationSection))
            .collect(Collectors.toCollection(TreeSet::new));
        Set<String> keys = Arrays.stream(MessageKey.values()).map(MessageKey::path)
            .collect(Collectors.toCollection(TreeSet::new));
        assertEquals(keys, leaves);
    }

    @Test
    void listKeysAreListsAndLineKeysAreLines() {
        YamlConfiguration yaml = bundled();
        for (MessageKey key : MessageKey.values()) {
            if (key.isList()) {
                assertTrue(yaml.isList(key.path()), key.path() + " should be a list");
            } else {
                assertTrue(yaml.isString(key.path()), key.path() + " should be a text line");
            }
        }
    }
}
