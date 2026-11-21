// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2026 CrateAgeGate contributors
package io.github.crateagegate.core;

import java.util.ArrayList;
import java.util.List;

/**
 * The look of the exchange menus: a striped awning on the top row, a frame down the sides and along the bottom, a dark
 * backdrop in the middle. Pure slot maths, no Bukkit types, so it can be tested.
 *
 * <p>Slots count from 0; row 1 is 0-8, row 2 is 9-17 and so on.
 */
public final class MenuLayout {

    public static final int COLUMNS = 9;

    /** Rows of the crate and reward menus. */
    public static final int BIG_ROWS = 6;
    public static final int BIG_SIZE = BIG_ROWS * COLUMNS;

    /** The title icon in the middle of the top row. */
    public static final int BANNER_SLOT = 4;

    /** Buttons in the bottom row of the big menus. */
    public static final int BACK_SLOT = 45;
    public static final int PREVIOUS_SLOT = 48;
    public static final int KEYS_SLOT = 49;
    public static final int NEXT_SLOT = 50;

    /** The glass pane (or nothing) behind the icons. */
    public enum Filler {
        AWNING_ORANGE,
        AWNING_WHITE,
        FRAME,
        BACKDROP
    }

    private MenuLayout() {
    }

    /** The filler of a slot in a menu with the given number of rows (2 or more). */
    public static Filler fillerAt(int slot, int rows) {
        if (rows < 2) {
            throw new IllegalArgumentException("rows < 2");
        }
        if (slot < 0 || slot >= rows * COLUMNS) {
            throw new IllegalArgumentException("slot " + slot + " is outside a menu of " + rows + " rows");
        }
        int row = slot / COLUMNS;
        int column = slot % COLUMNS;
        if (row == 0) {
            return column % 2 == 0 ? Filler.AWNING_ORANGE : Filler.AWNING_WHITE;
        }
        if (row == rows - 1) {
            return Filler.FRAME;
        }
        if (column == 0 || column == COLUMNS - 1) {
            return row == 1 ? Filler.AWNING_ORANGE : Filler.FRAME;
        }
        return Filler.BACKDROP;
    }

    /** The slots icons go into, left to right, top to bottom: everything inside the frame (columns 2 to 8). */
    public static List<Integer> contentSlots(int rows) {
        List<Integer> slots = new ArrayList<>();
        for (int row = 1; row < rows - 1; row++) {
            for (int column = 1; column < COLUMNS - 1; column++) {
                slots.add(row * COLUMNS + column);
            }
        }
        return List.copyOf(slots);
    }

    /** Icons per page in the big menus. */
    public static int pageSize() {
        return contentSlots(BIG_ROWS).size();
    }
}
