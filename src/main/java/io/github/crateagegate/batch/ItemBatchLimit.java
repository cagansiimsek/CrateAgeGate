// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2026 CrateAgeGate contributors
package io.github.crateagegate.batch;

import io.github.crateagegate.CrateAgeGatePlugin;
import io.github.crateagegate.text.MessageKey;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import su.nightexpress.excellentcrates.api.crate.Crate;
import su.nightexpress.excellentcrates.api.crate.batch.BatchPipelineComponent;
import su.nightexpress.excellentcrates.api.crate.item.CrateItemAPI;
import su.nightexpress.excellentcrates.api.crate.pipeline.PipelineAPI;
import su.nightexpress.excellentcrates.api.crate.pipeline.PipelineChain;
import su.nightexpress.excellentcrates.api.crate.pipeline.PipelinePhase;
import su.nightexpress.excellentcrates.api.crate.pipeline.PipelineStage;
import su.nightexpress.excellentcrates.api.crate.pipeline.PipelineStageOrder;
import su.nightexpress.excellentcrates.api.crate.pipeline.component.CrateSourcePipelineComponent;
import su.nightexpress.excellentcrates.api.crate.pipeline.component.PipelineComponentKeys;
import su.nightexpress.excellentcrates.api.crate.pipeline.context.PipelineContext;

/**
 * Opening several crate items at once (ExcellentCrates 7 batch: sneak + right-click) is limited to the crate items the
 * player holds. ExcellentCrates 7.3 itself only checks that one is held and then takes what is there, so picking 20 with
 * one pouch would pay 20 times. Two stages: before the amount menu the choice is capped at the count held; after it, the
 * count is checked again (the inventory can change while the menu is open) and the opening stops if too few are left.
 */
public final class ItemBatchLimit {

    private ItemBatchLimit() {
    }

    /** Registers both stages with ExcellentCrates. */
    public static void register(CrateAgeGatePlugin plugin, PipelineAPI pipeline, CrateItemAPI items) {
        pipeline.registerStage(PipelinePhase.PRE_ROLL, PipelineStageOrder.PRE_ROLL_BATCH_SELECTION - 1,
            new Cap(items));
        pipeline.registerStage(PipelinePhase.VALIDATION, PipelineStageOrder.VALIDATE_ITEM + 1,
            new Recheck(plugin, items));
    }

    /** How many items of {@code crate} the player carries (main inventory, armour and off hand). */
    static int held(Player player, Crate crate, CrateItemAPI items) {
        int count = 0;
        for (ItemStack stack : player.getInventory().getContents()) {
            if (stack != null && !stack.isEmpty() && items.isCrateItem(stack, crate)) {
                count += stack.getAmount();
            }
        }
        return count;
    }

    /**
     * Whether the opening comes from a crate ITEM of this crate (a pouch in the hand). A crate block opened with a key in the
     * hand also carries an item (the key), which must not count: the key is not a crate item, so the cap would be 0 and every
     * key opening was stopped (bug 2026-12-14, keys "don't work").
     */
    private static boolean fromItem(PipelineContext context, Crate crate, CrateItemAPI items) {
        CrateSourcePipelineComponent source = context.getComponentOrNull(PipelineComponentKeys.CRATE_SOURCE);
        if (source == null || source.getItemStack() == null || source.getItemStack().isEmpty()) {
            return false;
        }
        return items.isCrateItem(source.getItemStack(), crate);
    }

    private record Cap(CrateItemAPI items) implements PipelineStage {
        @Override
        public void intercept(Player player, Crate crate, PipelineContext context, PipelineChain chain) {
            BatchPipelineComponent batch = context.getComponentOrNull(PipelineComponentKeys.BATCH);
            if (batch != null && fromItem(context, crate, items)) {
                batch.limitMaxAllowed(Math.max(1, held(player, crate, items)));
            }
            chain.proceed(player, context);
        }
    }

    private record Recheck(CrateAgeGatePlugin plugin, CrateItemAPI items) implements PipelineStage {
        @Override
        public void intercept(Player player, Crate crate, PipelineContext context, PipelineChain chain) {
            BatchPipelineComponent batch = context.getComponentOrNull(PipelineComponentKeys.BATCH);
            if (batch != null && fromItem(context, crate, items) && held(player, crate, items) < batch.getSelectedAmount()) {
                plugin.messages().send(player, MessageKey.BATCH_NOT_ENOUGH);
                chain.abort();
                return;
            }
            chain.proceed(player, context);
        }
    }
}
