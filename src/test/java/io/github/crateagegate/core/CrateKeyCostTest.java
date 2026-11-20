// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2026 CrateAgeGate contributors
package io.github.crateagegate.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.crateagegate.core.CrateKeyCost.Entry;
import io.github.crateagegate.core.CrateKeyCost.Option;
import io.github.crateagegate.core.CrateKeyCost.Result;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class CrateKeyCostTest {

    private static Entry key(String id, int amount) {
        return new Entry(true, id, amount, true);
    }

    private static final Entry MONEY = new Entry(false, null, 0, true);

    @Test
    void oneOptionWithOneKey() {
        assertEquals(Optional.of(new Result("rare_key", 1)),
            CrateKeyCost.of(List.of(new Option(true, List.of(key("rare_key", 1))))));
    }

    @Test
    void entriesOfOneOptionAddUp() {
        assertEquals(Optional.of(new Result("rare_key", 3)),
            CrateKeyCost.of(List.of(new Option(true, List.of(key("rare_key", 1), key("rare_key", 2))))));
    }

    @Test
    void severalOptionsUseTheCheapest() {
        assertEquals(Optional.of(new Result("rare_key", 2)), CrateKeyCost.of(List.of(
            new Option(true, List.of(key("rare_key", 5))),
            new Option(true, List.of(key("RARE_KEY", 2))))));
    }

    @Test
    void disabledOptionsAreIgnored() {
        assertEquals(Optional.of(new Result("rare_key", 4)), CrateKeyCost.of(List.of(
            new Option(false, List.of(MONEY)),
            new Option(false, List.of(key("rare_key", 1))),
            new Option(true, List.of(key("rare_key", 4))))));
    }

    @Test
    void moneyAnywhereMeansNotOffered() {
        assertTrue(CrateKeyCost.of(List.of(new Option(true, List.of(key("rare_key", 1), MONEY)))).isEmpty());
        assertTrue(CrateKeyCost.of(List.of(
            new Option(true, List.of(key("rare_key", 1))),
            new Option(true, List.of(MONEY)))).isEmpty());
    }

    @Test
    void severalKindsOfKeyMeansNotOffered() {
        assertTrue(CrateKeyCost.of(List.of(new Option(true, List.of(key("a", 1), key("b", 1))))).isEmpty());
        assertTrue(CrateKeyCost.of(List.of(
            new Option(true, List.of(key("a", 1))),
            new Option(true, List.of(key("b", 1))))).isEmpty());
    }

    @Test
    void freeOrBrokenCratesAreNotOffered() {
        assertTrue(CrateKeyCost.of(List.of()).isEmpty());
        assertTrue(CrateKeyCost.of(List.of(new Option(false, List.of(key("a", 1))))).isEmpty());
        assertTrue(CrateKeyCost.of(List.of(new Option(true, List.of()))).isEmpty());
        assertTrue(CrateKeyCost.of(List.of(new Option(true, List.of(new Entry(true, "a", 1, false))))).isEmpty());
        assertTrue(CrateKeyCost.of(List.of(new Option(true, List.of(key("a", 0))))).isEmpty());
        assertTrue(CrateKeyCost.of(List.of(new Option(true, List.of(key(null, 1))))).isEmpty());
    }
}
