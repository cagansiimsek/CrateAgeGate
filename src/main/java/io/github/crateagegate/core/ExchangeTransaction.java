// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2026 CrateAgeGate contributors
package io.github.crateagegate.core;

import java.util.function.BooleanSupplier;

/**
 * The order of one exchange, without Paper types: count the keys, take the price, count again, check for a free
 * inventory slot, then give the reward.
 *
 * <ul>
 *   <li>Fewer keys than the price: nothing happens.</li>
 *   <li>Taking did not remove exactly the price: whatever was removed is given back, no reward.</li>
 *   <li>No free slot after taking (keys may have freed one): the price is given back, no reward.</li>
 *   <li>Once giving the reward has started, keys are never given back, even when giving fails.</li>
 * </ul>
 */
public final class ExchangeTransaction {

    /** The player's keys of one kind. */
    public interface KeyWallet {
        int count();

        /** May remove fewer than asked, or throw. */
        void take(int amount);

        void giveBack(int amount);
    }

    public enum Outcome { DONE, NOT_ENOUGH_KEYS, TAKE_MISMATCH, INVENTORY_FULL, GIVE_FAILED }

    /**
     * @param outcome what happened
     * @param before  keys before taking
     * @param taken   keys actually removed (0 when nothing was taken)
     * @param givenBack keys given back
     * @param error   the error of taking or giving, if any
     */
    public record Result(Outcome outcome, int before, int taken, int givenBack, RuntimeException error) {
    }

    private ExchangeTransaction() {
    }

    /** Gives keys back; a failure is returned (and reported by the caller with 0 given back), never thrown. */
    private static RuntimeException giveBack(KeyWallet wallet, int amount) {
        try {
            wallet.giveBack(amount);
            return null;
        } catch (RuntimeException e) {
            return e;
        }
    }

    public static Result run(int price, KeyWallet wallet, BooleanSupplier hasFreeSlot, Runnable giveReward) {
        if (price < 1) {
            throw new IllegalArgumentException("price < 1");
        }
        int before = wallet.count();
        if (before < price) {
            return new Result(Outcome.NOT_ENOUGH_KEYS, before, 0, 0, null);
        }
        RuntimeException takeError = null;
        try {
            wallet.take(price);
        } catch (RuntimeException e) {
            takeError = e;
        }
        int taken = before - wallet.count();
        if (taken != price) {
            int back = Math.max(0, taken);
            RuntimeException backError = back > 0 ? giveBack(wallet, back) : null;
            return new Result(Outcome.TAKE_MISMATCH, before, taken, backError == null ? back : 0,
                takeError != null ? takeError : backError);
        }
        if (!hasFreeSlot.getAsBoolean()) {
            RuntimeException backError = giveBack(wallet, price);
            if (backError != null) {
                return new Result(Outcome.TAKE_MISMATCH, before, taken, 0, backError);
            }
            return new Result(Outcome.INVENTORY_FULL, before, taken, price, null);
        }
        try {
            giveReward.run();
        } catch (RuntimeException e) {
            return new Result(Outcome.GIVE_FAILED, before, taken, 0, e);
        }
        return new Result(Outcome.DONE, before, taken, 0, null);
    }
}
