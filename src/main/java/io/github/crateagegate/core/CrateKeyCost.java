// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2026 CrateAgeGate contributors
package io.github.crateagegate.core;

import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

/**
 * Decides which key a crate is paid with in the exchange and how many keys one opening costs.
 *
 * <p>A crate qualifies only when it has at least one enabled cost option and every enabled option consists only of valid
 * key entries, all of the same key. Anything else (a free crate, money in any option, an empty or broken option,
 * several kinds of key) does not qualify.
 *
 * <p>Keys per opening: one option costs the sum of its entries. When there are several options, a player chooses
 * which one to pay for each opening, so one opening really costs the cheapest option: the smallest sum is used.
 */
public final class CrateKeyCost {

    /** One entry of a cost option. {@code keyEntry} is false for any non-key entry, such as money. */
    public record Entry(boolean keyEntry, String keyId, int amount, boolean valid) {
    }

    /** One cost option of a crate. */
    public record Option(boolean enabled, List<Entry> entries) {
    }

    /** The key (id in lower case, as ExcellentCrates looks keys up) and the keys one opening costs. */
    public record Result(String keyId, int keysPerOpening) {
    }

    private CrateKeyCost() {
    }

    public static Optional<Result> of(List<Option> options) {
        Set<String> keyIds = new HashSet<>();
        long cheapest = Long.MAX_VALUE;
        for (Option option : options) {
            if (!option.enabled()) {
                continue;
            }
            if (option.entries().isEmpty()) {
                return Optional.empty();
            }
            long sum = 0;
            for (Entry entry : option.entries()) {
                if (!entry.keyEntry() || !entry.valid() || entry.amount() < 1 || entry.keyId() == null
                    || entry.keyId().isBlank()) {
                    return Optional.empty();
                }
                keyIds.add(entry.keyId().toLowerCase(Locale.ROOT));
                sum += entry.amount();
            }
            cheapest = Math.min(cheapest, sum);
        }
        if (keyIds.size() != 1 || cheapest > Integer.MAX_VALUE) {
            return Optional.empty();
        }
        return Optional.of(new Result(keyIds.iterator().next(), (int) cheapest));
    }
}
