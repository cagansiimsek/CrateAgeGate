// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2026 CrateAgeGate contributors
package io.github.crateagegate.core;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class ChanceFormatTest {

    @Test
    void wholeNumbersHaveNoDecimals() {
        assertEquals("5", ChanceFormat.percent(5.0));
        assertEquals("50", ChanceFormat.percent(50.0));
        assertEquals("100", ChanceFormat.percent(100.0));
    }

    @Test
    void largeChancesGetOneDecimal() {
        assertEquals("12.3", ChanceFormat.percent(12.345));
        assertEquals("33.3", ChanceFormat.percent(33.3333));
    }

    @Test
    void smallChancesGetTwoDecimals() {
        assertEquals("0.46", ChanceFormat.percent(0.456));
        assertEquals("2.5", ChanceFormat.percent(2.5));
    }

    @Test
    void tinyAndBadValues() {
        assertEquals("<0.01", ChanceFormat.percent(0.004));
        assertEquals("0", ChanceFormat.percent(0));
        assertEquals("0", ChanceFormat.percent(-1));
        assertEquals("0", ChanceFormat.percent(Double.NaN));
        assertEquals("0", ChanceFormat.percent(Double.POSITIVE_INFINITY));
    }
}
