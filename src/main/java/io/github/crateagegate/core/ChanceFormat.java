// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2026 CrateAgeGate contributors
package io.github.crateagegate.core;

import java.util.Locale;

/** Writes a chance in percent for a lore line: short, no trailing zeros, never "0". */
public final class ChanceFormat {

    private ChanceFormat() {
    }

    /** 12.345 gives "12.3", 5.0 gives "5", 0.456 gives "0.46", 0.004 gives "<0.01". Bad values give "0". */
    public static String percent(double chance) {
        if (!(chance > 0) || Double.isInfinite(chance)) {
            return "0";
        }
        if (chance < 0.01) {
            return "<0.01";
        }
        String text = String.format(Locale.ROOT, chance >= 10 ? "%.1f" : "%.2f", chance);
        if (text.indexOf('.') >= 0) {
            text = text.replaceAll("0+$", "");
            if (text.endsWith(".")) {
                text = text.substring(0, text.length() - 1);
            }
        }
        return text;
    }
}
