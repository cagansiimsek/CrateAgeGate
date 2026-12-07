// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2026 CrateAgeGate contributors
package io.github.crateagegate.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import io.github.crateagegate.core.ExchangeTransaction.Outcome;
import io.github.crateagegate.core.ExchangeTransaction.Result;
import org.junit.jupiter.api.Test;

class ExchangeTransactionTest {

    /** A wallet that can be told to take less than asked or to throw. */
    private static final class FakeWallet implements ExchangeTransaction.KeyWallet {
        int keys;
        int takeLimit = Integer.MAX_VALUE;
        RuntimeException takeError;
        RuntimeException giveBackError;
        int givenBack;

        FakeWallet(int keys) {
            this.keys = keys;
        }

        @Override
        public int count() {
            return keys;
        }

        @Override
        public void take(int amount) {
            keys -= Math.min(Math.min(amount, takeLimit), keys);
            if (takeError != null) {
                throw takeError;
            }
        }

        @Override
        public void giveBack(int amount) {
            if (giveBackError != null) {
                throw giveBackError;
            }
            keys += amount;
            givenBack += amount;
        }
    }

    private int rewardsGiven;

    private void give() {
        rewardsGiven++;
    }

    @Test
    void exactPriceIsTakenAndTheRewardGiven() {
        FakeWallet wallet = new FakeWallet(20);
        Result result = ExchangeTransaction.run(20, wallet, () -> true, this::give);
        assertEquals(Outcome.DONE, result.outcome());
        assertEquals(0, wallet.keys);
        assertEquals(0, wallet.givenBack);
        assertEquals(1, rewardsGiven);
    }

    @Test
    void oneKeyShortChangesNothing() {
        FakeWallet wallet = new FakeWallet(19);
        Result result = ExchangeTransaction.run(20, wallet, () -> true, this::give);
        assertEquals(Outcome.NOT_ENOUGH_KEYS, result.outcome());
        assertEquals(19, wallet.keys);
        assertEquals(19, result.before());
        assertEquals(0, rewardsGiven);
    }

    @Test
    void takingFewerThanAskedGivesBackOnlyWhatWasTaken() {
        FakeWallet wallet = new FakeWallet(30);
        wallet.takeLimit = 7;
        Result result = ExchangeTransaction.run(20, wallet, () -> true, this::give);
        assertEquals(Outcome.TAKE_MISMATCH, result.outcome());
        assertEquals(7, result.taken());
        assertEquals(7, wallet.givenBack);
        assertEquals(30, wallet.keys);
        assertEquals(0, rewardsGiven);
    }

    @Test
    void takingThatThrowsGivesBackWhatWasTaken() {
        FakeWallet wallet = new FakeWallet(30);
        wallet.takeLimit = 5;
        wallet.takeError = new IllegalStateException("broken");
        Result result = ExchangeTransaction.run(20, wallet, () -> true, this::give);
        assertEquals(Outcome.TAKE_MISMATCH, result.outcome());
        assertEquals(5, wallet.givenBack);
        assertSame(wallet.takeError, result.error());
        assertEquals(0, rewardsGiven);
    }

    @Test
    void takingNothingGivesNothingBack() {
        FakeWallet wallet = new FakeWallet(30);
        wallet.takeLimit = 0;
        Result result = ExchangeTransaction.run(20, wallet, () -> true, this::give);
        assertEquals(Outcome.TAKE_MISMATCH, result.outcome());
        assertEquals(0, wallet.givenBack);
        assertEquals(0, rewardsGiven);
    }

    @Test
    void freeSlotIsCheckedAfterTakingSoKeysCanFreeIt() {
        FakeWallet wallet = new FakeWallet(20);
        // The slot is free only once all keys are gone, like a full inventory where one slot held the keys.
        Result result = ExchangeTransaction.run(20, wallet, () -> wallet.keys == 0, this::give);
        assertEquals(Outcome.DONE, result.outcome());
        assertEquals(1, rewardsGiven);
    }

    @Test
    void noFreeSlotGivesThePriceBack() {
        FakeWallet wallet = new FakeWallet(25);
        Result result = ExchangeTransaction.run(20, wallet, () -> false, this::give);
        assertEquals(Outcome.INVENTORY_FULL, result.outcome());
        assertEquals(20, wallet.givenBack);
        assertEquals(25, wallet.keys);
        assertEquals(0, rewardsGiven);
    }

    @Test
    void neverGivesBackOnceGivingStarted() {
        FakeWallet wallet = new FakeWallet(20);
        RuntimeException failure = new IllegalStateException("command failed");
        Result result = ExchangeTransaction.run(20, wallet, () -> true, () -> {
            rewardsGiven++;
            throw failure;
        });
        assertEquals(Outcome.GIVE_FAILED, result.outcome());
        assertSame(failure, result.error());
        assertEquals(0, wallet.givenBack);
        assertEquals(0, wallet.keys);
        assertEquals(1, rewardsGiven);
    }

    @Test
    void rejectsAPriceBelowOne() {
        assertThrows(IllegalArgumentException.class,
            () -> ExchangeTransaction.run(0, new FakeWallet(5), () -> true, this::give));
    }

    @Test
    void aFailedGiveBackIsReportedNotThrown() {
        FakeWallet wallet = new FakeWallet(20);
        wallet.giveBackError = new IllegalStateException("store down");
        Result result = ExchangeTransaction.run(10, wallet, () -> false, this::give);
        assertEquals(Outcome.TAKE_MISMATCH, result.outcome());
        assertEquals(10, result.taken());
        assertEquals(0, result.givenBack());
        assertSame(wallet.giveBackError, result.error());
        assertEquals(0, rewardsGiven);
    }
}
