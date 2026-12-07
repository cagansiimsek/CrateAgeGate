// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2026 CrateAgeGate contributors
package io.github.crateagegate.core;

import io.github.crateagegate.api.AgeStatus;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * The values of {@code config.yml}. A wrong value keeps its default and is reported as a problem naming the file, key
 * and value.
 *
 * @param gateEnabled     {@code gate.enabled}
 * @param questionDelay   {@code gate.question-delay-ticks}, ticks between a stopped opening and the age question (1 to 200)
 * @param who             {@code exchange.who}
 * @param pricing         {@code exchange.pricing}
 * @param costMultiplier  {@code exchange.cost-multiplier}
 * @param maxCost         {@code exchange.max-cost} (0 = no maximum)
 * @param excludedCrates  {@code exchange.excluded-crates}, lower case crate ids
 * @param excludedRewards {@code exchange.excluded-rewards}, lower case {@code crate:reward} pairs
 */
public record Settings(boolean gateEnabled, GateScope gateScope, int questionDelay, Who who, Pricing pricing, double costMultiplier, int maxCost,
                       Set<String> excludedCrates, Set<String> excludedRewards) {

    public static final String FILE = "config.yml";

    /** Which crate openings the age question stops. */
    public enum GateScope {
        /** Every crate opening, also crates opened without a key (such as item crates). */
        ALL,
        /** Only crates that cost keys to open. */
        KEY_CRATES
    }

    /** Who may use the key exchange. */
    public enum Who {
        /** Only players whose stored answer is {@link AgeStatus#MINOR}. */
        MINORS,
        /** Every player with the permission, whatever their answer. */
        EVERYONE;

        public boolean allows(Optional<AgeStatus> status) {
            return this == EVERYONE || status.orElse(null) == AgeStatus.MINOR;
        }
    }

    /** How a reward's key price is worked out. */
    public enum Pricing {
        /** From the reward's own chance: a 1% reward costs 100 keys at multiplier 1. */
        CHANCE,
        /** From the chance of its rarity: every reward of a rarity rolled 25% of the time costs 4 keys at multiplier 1. */
        RARITY
    }

    public Settings {
        excludedCrates = Collections.unmodifiableSet(new LinkedHashSet<>(excludedCrates));
        excludedRewards = Collections.unmodifiableSet(new LinkedHashSet<>(excludedRewards));
    }

    public static Settings defaults() {
        return new Settings(true, GateScope.ALL, 10, Who.MINORS, Pricing.CHANCE, 1.0, 0, Set.of(), Set.of());
    }

    public boolean isCrateExcluded(String crateId) {
        return excludedCrates.contains(crateId.toLowerCase(Locale.ROOT));
    }

    public boolean isRewardExcluded(String crateId, String rewardId) {
        return isCrateExcluded(crateId)
            || excludedRewards.contains(crateId.toLowerCase(Locale.ROOT) + ":" + rewardId.toLowerCase(Locale.ROOT));
    }

    /**
     * Reads the settings from flat {@code key -> value} pairs (as YAML gives them).
     *
     * @param values   the values; a missing key keeps its default silently
     * @param problems receives one line per wrong value
     */
    public static Settings parse(Map<String, ?> values, List<String> problems) {
        Settings d = defaults();
        boolean gateEnabled = readBoolean(values, "gate.enabled", d.gateEnabled(), problems);
        GateScope gateScope = readGateScope(values, d.gateScope(), problems);
        int questionDelay = readDelay(values, d.questionDelay(), problems);
        Who who = readWho(values, d.who(), problems);
        Pricing pricing = readPricing(values, d.pricing(), problems);
        double multiplier = readMultiplier(values, d.costMultiplier(), problems);
        int maxCost = readMaxCost(values, d.maxCost(), problems);
        Set<String> crates = readIds(values, "exchange.excluded-crates", false, problems);
        Set<String> rewards = readIds(values, "exchange.excluded-rewards", true, problems);
        return new Settings(gateEnabled, gateScope, questionDelay, who, pricing, multiplier, maxCost, crates, rewards);
    }

    private static boolean readBoolean(Map<String, ?> values, String key, boolean fallback, List<String> problems) {
        Object raw = values.get(key);
        if (raw == null) {
            return fallback;
        }
        if (raw instanceof Boolean b) {
            return b;
        }
        problems.add(problem(key, raw, "expected true or false"));
        return fallback;
    }

    private static int readDelay(Map<String, ?> values, int fallback, List<String> problems) {
        String key = "gate.question-delay-ticks";
        Object raw = values.get(key);
        if (raw == null) {
            return fallback;
        }
        if ((raw instanceof Integer || raw instanceof Long || raw instanceof Short) && ((Number) raw).longValue() >= 1
            && ((Number) raw).longValue() <= 200) {
            return ((Number) raw).intValue();
        }
        problems.add(problem(key, raw, "expected a whole number from 1 to 200"));
        return fallback;
    }

    private static GateScope readGateScope(Map<String, ?> values, GateScope fallback, List<String> problems) {
        String key = "gate.crates";
        Object raw = values.get(key);
        if (raw == null) {
            return fallback;
        }
        String text = String.valueOf(raw).trim().toLowerCase(Locale.ROOT);
        return switch (text) {
            case "all" -> GateScope.ALL;
            case "key-crates" -> GateScope.KEY_CRATES;
            default -> {
                problems.add(problem(key, raw, "expected all or key-crates"));
                yield fallback;
            }
        };
    }

    private static Who readWho(Map<String, ?> values, Who fallback, List<String> problems) {
        String key = "exchange.who";
        Object raw = values.get(key);
        if (raw == null) {
            return fallback;
        }
        String text = String.valueOf(raw).trim().toLowerCase(Locale.ROOT);
        return switch (text) {
            case "minors" -> Who.MINORS;
            case "everyone" -> Who.EVERYONE;
            default -> {
                problems.add(problem(key, raw, "expected minors or everyone"));
                yield fallback;
            }
        };
    }

    private static Pricing readPricing(Map<String, ?> values, Pricing fallback, List<String> problems) {
        String key = "exchange.pricing";
        Object raw = values.get(key);
        if (raw == null) {
            return fallback;
        }
        String text = String.valueOf(raw).trim().toLowerCase(Locale.ROOT);
        return switch (text) {
            case "chance" -> Pricing.CHANCE;
            case "rarity" -> Pricing.RARITY;
            default -> {
                problems.add(problem(key, raw, "expected chance or rarity"));
                yield fallback;
            }
        };
    }

    private static double readMultiplier(Map<String, ?> values, double fallback, List<String> problems) {
        String key = "exchange.cost-multiplier";
        Object raw = values.get(key);
        if (raw == null) {
            return fallback;
        }
        if (raw instanceof Number n && n.doubleValue() > 0 && Double.isFinite(n.doubleValue())) {
            return n.doubleValue();
        }
        problems.add(problem(key, raw, "expected a number greater than 0"));
        return fallback;
    }

    private static int readMaxCost(Map<String, ?> values, int fallback, List<String> problems) {
        String key = "exchange.max-cost";
        Object raw = values.get(key);
        if (raw == null) {
            return fallback;
        }
        if ((raw instanceof Integer || raw instanceof Long || raw instanceof Short) && ((Number) raw).longValue() >= 0
            && ((Number) raw).longValue() <= Integer.MAX_VALUE) {
            return ((Number) raw).intValue();
        }
        problems.add(problem(key, raw, "expected a whole number, 0 or more"));
        return fallback;
    }

    private static Set<String> readIds(Map<String, ?> values, String key, boolean pairs, List<String> problems) {
        Object raw = values.get(key);
        Set<String> result = new LinkedHashSet<>();
        if (raw == null) {
            return result;
        }
        if (!(raw instanceof List<?> list)) {
            problems.add(problem(key, raw, "expected a list"));
            return result;
        }
        List<String> bad = new ArrayList<>();
        for (Object entry : list) {
            String text = entry == null ? "" : String.valueOf(entry).trim().toLowerCase(Locale.ROOT);
            if (valid(text, pairs)) {
                result.add(text);
            } else {
                bad.add(String.valueOf(entry));
            }
        }
        for (String entry : bad) {
            problems.add(FILE + ": " + key + " entry '" + entry + "' is not valid ("
                + (pairs ? "expected crate_id:reward_id" : "expected a crate id") + "); the entry is ignored.");
        }
        return result;
    }

    private static boolean valid(String text, boolean pair) {
        if (text.isEmpty() || text.chars().anyMatch(Character::isWhitespace)) {
            return false;
        }
        if (!pair) {
            return text.indexOf(':') < 0;
        }
        int colon = text.indexOf(':');
        return colon > 0 && colon < text.length() - 1 && text.indexOf(':', colon + 1) < 0;
    }

    private static String problem(String key, Object value, String expected) {
        return FILE + ": " + key + " = '" + value + "' is not valid (" + expected + "); the default is used.";
    }
}
