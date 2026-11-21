// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2026 CrateAgeGate contributors
package io.github.crateagegate.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.crateagegate.core.MenuLayout.Filler;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class MenuLayoutTest {

    @Test
    void bigMenuHasTwentyEightContentSlotsInsideTheFrame() {
        List<Integer> slots = MenuLayout.contentSlots(MenuLayout.BIG_ROWS);
        assertEquals(28, slots.size());
        assertEquals(28, MenuLayout.pageSize());
        assertEquals(10, slots.get(0));
        assertEquals(43, slots.get(27));
        for (int slot : slots) {
            assertEquals(Filler.BACKDROP, MenuLayout.fillerAt(slot, MenuLayout.BIG_ROWS));
        }
    }

    @Test
    void contentSlotsAreAscendingAndUnique() {
        List<Integer> slots = MenuLayout.contentSlots(MenuLayout.BIG_ROWS);
        assertEquals(slots.size(), new HashSet<>(slots).size());
        for (int i = 1; i < slots.size(); i++) {
            assertTrue(slots.get(i) > slots.get(i - 1));
        }
    }

    @Test
    void buttonsAreInTheBottomRowAndNeverOnContentSlots() {
        Set<Integer> content = new HashSet<>(MenuLayout.contentSlots(MenuLayout.BIG_ROWS));
        int[] buttons = {MenuLayout.BACK_SLOT, MenuLayout.PREVIOUS_SLOT, MenuLayout.KEYS_SLOT, MenuLayout.NEXT_SLOT};
        Set<Integer> distinct = new HashSet<>();
        for (int slot : buttons) {
            assertTrue(slot >= 45 && slot < MenuLayout.BIG_SIZE);
            assertFalse(content.contains(slot));
            assertTrue(distinct.add(slot));
        }
        assertTrue(MenuLayout.BANNER_SLOT < 9);
    }

    @Test
    void topRowAlternatesOrangeAndWhite() {
        assertEquals(Filler.AWNING_ORANGE, MenuLayout.fillerAt(0, 6));
        assertEquals(Filler.AWNING_WHITE, MenuLayout.fillerAt(1, 6));
        assertEquals(Filler.AWNING_ORANGE, MenuLayout.fillerAt(8, 6));
    }

    @Test
    void sidesBottomAndBackdrop() {
        assertEquals(Filler.AWNING_ORANGE, MenuLayout.fillerAt(9, 6));
        assertEquals(Filler.AWNING_ORANGE, MenuLayout.fillerAt(17, 6));
        assertEquals(Filler.FRAME, MenuLayout.fillerAt(18, 6));
        assertEquals(Filler.FRAME, MenuLayout.fillerAt(26, 6));
        assertEquals(Filler.FRAME, MenuLayout.fillerAt(45, 6));
        assertEquals(Filler.FRAME, MenuLayout.fillerAt(53, 6));
        assertEquals(Filler.BACKDROP, MenuLayout.fillerAt(13, 6));
    }

    @Test
    void confirmMenuOfThreeRows() {
        assertEquals(List.of(10, 11, 12, 13, 14, 15, 16), MenuLayout.contentSlots(3));
        assertEquals(Filler.FRAME, MenuLayout.fillerAt(26, 3));
        assertEquals(Filler.AWNING_ORANGE, MenuLayout.fillerAt(9, 3));
    }

    @Test
    void pagesFollowThePageSize() {
        PageLayout layout = new PageLayout(29, MenuLayout.pageSize());
        assertEquals(2, layout.pageCount());
        assertEquals(28, layout.to(0));
        assertEquals(29, layout.to(1));
    }

    @Test
    void rejectsBadInput() {
        assertThrows(IllegalArgumentException.class, () -> MenuLayout.fillerAt(54, 6));
        assertThrows(IllegalArgumentException.class, () -> MenuLayout.fillerAt(-1, 6));
        assertThrows(IllegalArgumentException.class, () -> MenuLayout.fillerAt(0, 1));
    }
}
