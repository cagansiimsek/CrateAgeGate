// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2026 CrateAgeGate contributors
package io.github.crateagegate.core;

/**
 * Splits a list into pages. Pages are numbered from 0. An empty list still has one (empty) page.
 *
 * @param itemCount number of entries, 0 or more
 * @param pageSize  entries per page, 1 or more
 */
public record PageLayout(int itemCount, int pageSize) {

    public PageLayout {
        if (itemCount < 0) {
            throw new IllegalArgumentException("itemCount < 0");
        }
        if (pageSize < 1) {
            throw new IllegalArgumentException("pageSize < 1");
        }
    }

    public int pageCount() {
        return Math.max(1, (itemCount + pageSize - 1) / pageSize);
    }

    /** A page number forced into 0 .. pageCount - 1. */
    public int clamp(int page) {
        return Math.max(0, Math.min(page, pageCount() - 1));
    }

    /** Index of the first entry on the page (inclusive). */
    public int from(int page) {
        return clamp(page) * pageSize;
    }

    /** Index after the last entry on the page (exclusive). */
    public int to(int page) {
        return Math.min(itemCount, from(page) + pageSize);
    }

    public boolean hasPrevious(int page) {
        return clamp(page) > 0;
    }

    public boolean hasNext(int page) {
        return clamp(page) < pageCount() - 1;
    }
}
