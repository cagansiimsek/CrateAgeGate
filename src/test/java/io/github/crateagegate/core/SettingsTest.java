// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2026 CrateAgeGate contributors
package io.github.crateagegate.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.crateagegate.api.AgeStatus;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

class SettingsTest {

    @Test
    void missingKeysKeepDefaultsWithoutProblems() {
        List<String> problems = new ArrayList<>();
        assertEquals(Settings.defaults(), Settings.parse(Map.of(), problems));
        assertTrue(problems.isEmpty());
    }

    @Test
    void bundledConfigMatchesTheDefaults() {
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(new InputStreamReader(
            Objects.requireNonNull(getClass().getResourceAsStream("/config.yml")), StandardCharsets.UTF_8));
        List<String> problems = new ArrayList<>();
        Settings settings = Settings.parse(yaml.getValues(true), problems);
        assertEquals(List.of(), problems);
        assertEquals(Settings.defaults(), settings);
    }

    @Test
    void readsValidValues() {
        Map<String, Object> values = new HashMap<>();
        values.put("gate.enabled", false);
        values.put("exchange.who", "Everyone");
        values.put("exchange.pricing", "Rarity");
        values.put("exchange.cost-multiplier", 1.5);
        values.put("exchange.max-cost", 200);
        values.put("exchange.excluded-crates", List.of("Legendary_Crate"));
        values.put("exchange.excluded-rewards", List.of("common_crate:Big_Prize"));
        List<String> problems = new ArrayList<>();
        Settings settings = Settings.parse(values, problems);
        assertTrue(problems.isEmpty());
        assertFalse(settings.gateEnabled());
        assertEquals(Settings.Who.EVERYONE, settings.who());
        assertEquals(Settings.Pricing.RARITY, settings.pricing());
        assertEquals(1.5, settings.costMultiplier());
        assertEquals(200, settings.maxCost());
        assertTrue(settings.isCrateExcluded("legendary_crate"));
        assertTrue(settings.isRewardExcluded("legendary_crate", "anything"));
        assertTrue(settings.isRewardExcluded("COMMON_CRATE", "big_prize"));
        assertFalse(settings.isRewardExcluded("common_crate", "other"));
    }

    @Test
    void wholeNumberMultiplierIsAccepted() {
        List<String> problems = new ArrayList<>();
        assertEquals(2.0, Settings.parse(Map.of("exchange.cost-multiplier", 2), problems).costMultiplier());
        assertTrue(problems.isEmpty());
    }

    @Test
    void wrongValuesKeepDefaultsAndAreNamed() {
        Map<String, Object> values = new HashMap<>();
        values.put("gate.enabled", "yes please");
        values.put("exchange.who", "adults");
        values.put("exchange.pricing", "value");
        values.put("exchange.cost-multiplier", -2.0);
        values.put("exchange.max-cost", 2.5);
        values.put("exchange.excluded-crates", "legendary_crate");
        values.put("exchange.excluded-rewards", List.of("no_colon", "ok_crate:ok_reward", "a:b:c"));
        List<String> problems = new ArrayList<>();
        Settings settings = Settings.parse(values, problems);

        assertEquals(Settings.defaults().gateEnabled(), settings.gateEnabled());
        assertEquals(Settings.defaults().who(), settings.who());
        assertEquals(Settings.defaults().pricing(), settings.pricing());
        assertEquals(Settings.defaults().costMultiplier(), settings.costMultiplier());
        assertEquals(Settings.defaults().maxCost(), settings.maxCost());
        assertEquals(Set.of(), settings.excludedCrates());
        assertEquals(Set.of("ok_crate:ok_reward"), settings.excludedRewards());

        assertEquals(8, problems.size(), problems.toString());
        assertTrue(problems.contains("config.yml: exchange.pricing = 'value' is not valid (expected chance or rarity); "
            + "the default is used."), problems.toString());
        assertTrue(problems.contains("config.yml: gate.enabled = 'yes please' is not valid (expected true or false); "
            + "the default is used."), problems.toString());
        assertTrue(problems.stream().anyMatch(p -> p.contains("exchange.who = 'adults'")));
        assertTrue(problems.stream().anyMatch(p -> p.contains("exchange.cost-multiplier = '-2.0'")));
        assertTrue(problems.stream().anyMatch(p -> p.contains("exchange.max-cost = '2.5'")));
        assertTrue(problems.stream().anyMatch(p -> p.contains("exchange.excluded-crates = 'legendary_crate'")));
        assertTrue(problems.stream().anyMatch(p -> p.contains("entry 'no_colon'")));
        assertTrue(problems.stream().anyMatch(p -> p.contains("entry 'a:b:c'")));
    }

    @Test
    void negativeMaxCostIsRejected() {
        List<String> problems = new ArrayList<>();
        assertEquals(0, Settings.parse(Map.of("exchange.max-cost", -1), problems).maxCost());
        assertEquals(1, problems.size());
    }

    @Test
    void questionDelayIsReadAndChecked() {
        List<String> problems = new ArrayList<>();
        assertEquals(10, Settings.defaults().questionDelay());
        assertEquals(40, Settings.parse(Map.of("gate.question-delay-ticks", 40), problems).questionDelay());
        assertTrue(problems.isEmpty());
        assertEquals(10, Settings.parse(Map.of("gate.question-delay-ticks", 0), problems).questionDelay());
        assertEquals(10, Settings.parse(Map.of("gate.question-delay-ticks", 201), problems).questionDelay());
        assertEquals(10, Settings.parse(Map.of("gate.question-delay-ticks", "soon"), problems).questionDelay());
        assertEquals(3, problems.size());
    }

    @Test
    void gateScopeIsReadAndChecked() {
        List<String> problems = new ArrayList<>();
        assertEquals(Settings.GateScope.ALL, Settings.defaults().gateScope());
        assertEquals(Settings.GateScope.KEY_CRATES, Settings.parse(Map.of("gate.crates", "Key-Crates"), problems).gateScope());
        assertEquals(Settings.GateScope.ALL, Settings.parse(Map.of("gate.crates", "all"), problems).gateScope());
        assertTrue(problems.isEmpty());
        assertEquals(Settings.GateScope.ALL, Settings.parse(Map.of("gate.crates", "some"), problems).gateScope());
        assertEquals(1, problems.size());
    }

    @Test
    void whoDecidesExchangeAccess() {
        assertTrue(Settings.Who.MINORS.allows(Optional.of(AgeStatus.MINOR)));
        assertFalse(Settings.Who.MINORS.allows(Optional.of(AgeStatus.ADULT)));
        assertFalse(Settings.Who.MINORS.allows(Optional.empty()));
        assertTrue(Settings.Who.EVERYONE.allows(Optional.of(AgeStatus.ADULT)));
        assertTrue(Settings.Who.EVERYONE.allows(Optional.empty()));
    }
}
