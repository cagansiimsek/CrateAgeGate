// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2026 CrateAgeGate contributors
package io.github.crateagegate.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class PageLayoutTest {

    @Test
    void emptyListHasOneEmptyPage() {
        PageLayout layout = new PageLayout(0, 45);
        assertEquals(1, layout.pageCount());
        assertEquals(0, layout.from(0));
        assertEquals(0, layout.to(0));
        assertFalse(layout.hasPrevious(0));
        assertFalse(layout.hasNext(0));
    }

    @Test
    void exactlyOneFullPage() {
        PageLayout layout = new PageLayout(45, 45);
        assertEquals(1, layout.pageCount());
        assertEquals(45, layout.to(0));
        assertFalse(layout.hasNext(0));
    }

    @Test
    void secondPageHoldsTheRest() {
        PageLayout layout = new PageLayout(46, 45);
        assertEquals(2, layout.pageCount());
        assertTrue(layout.hasNext(0));
        assertEquals(45, layout.from(1));
        assertEquals(46, layout.to(1));
        assertTrue(layout.hasPrevious(1));
        assertFalse(layout.hasNext(1));
    }

    @Test
    void pageNumbersOutsideTheRangeAreClamped() {
        PageLayout layout = new PageLayout(100, 45);
        assertEquals(0, layout.clamp(-3));
        assertEquals(2, layout.clamp(9));
        assertEquals(90, layout.from(9));
        assertEquals(100, layout.to(9));
    }

    @Test
    void rejectsBadSizes() {
        assertThrows(IllegalArgumentException.class, () -> new PageLayout(-1, 45));
        assertThrows(IllegalArgumentException.class, () -> new PageLayout(1, 0));
    }
}
