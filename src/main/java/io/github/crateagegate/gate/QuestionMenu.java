// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2026 CrateAgeGate contributors
package io.github.crateagegate.gate;

import io.github.crateagegate.CrateAgeGatePlugin;
import io.github.crateagegate.api.AgeAnsweredEvent;
import io.github.crateagegate.api.AgeStatus;
import io.github.crateagegate.menu.Menu;
import io.github.crateagegate.storage.AgeService.AnswerResult;
import io.github.crateagegate.text.MessageKey;
import io.github.crateagegate.text.Messages;
import org.bukkit.Material;
import org.bukkit.entity.Player;

/** The age question: a warning, a green "18 or older" and a red "under 18" button. Closing it stores nothing. */
public final class QuestionMenu extends Menu {

    private static final int INFO_SLOT = 4;
    private static final int ADULT_SLOT = 20;
    private static final int MINOR_SLOT = 24;

    private final CrateAgeGatePlugin plugin;
    private boolean answered;

    public QuestionMenu(CrateAgeGatePlugin plugin) {
        super(27, plugin.messages().component(MessageKey.QUESTION_TITLE));
        this.plugin = plugin;
        Messages m = plugin.messages();
        getInventory().setItem(INFO_SLOT, button(Material.BOOK,
            m.itemText(MessageKey.QUESTION_INFO_NAME), m.itemLines(MessageKey.QUESTION_INFO_LORE)));
        getInventory().setItem(ADULT_SLOT, button(Material.LIME_CONCRETE,
            m.itemText(MessageKey.QUESTION_ADULT_NAME), m.itemLines(MessageKey.QUESTION_ADULT_LORE)));
        getInventory().setItem(MINOR_SLOT, button(Material.RED_CONCRETE,
            m.itemText(MessageKey.QUESTION_MINOR_NAME), m.itemLines(MessageKey.QUESTION_MINOR_LORE)));
    }

    @Override
    public void click(Player player, int slot) {
        AgeStatus choice = slot == ADULT_SLOT ? AgeStatus.ADULT : slot == MINOR_SLOT ? AgeStatus.MINOR : null;
        if (choice == null || answered) {
            return;
        }
        answered = true;
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            if (player.getOpenInventory().getTopInventory().getHolder(false) == this) {
                player.closeInventory();
            }
        });
        plugin.ages().answer(player, choice, (result, stored) -> {
            if (!player.isOnline()) {
                return;
            }
            switch (result) {
                case SAVED -> {
                    plugin.messages().send(player, choice == AgeStatus.ADULT
                        ? MessageKey.GATE_ANSWERED_ADULT : MessageKey.GATE_ANSWERED_MINOR);
                    plugin.getServer().getPluginManager().callEvent(new AgeAnsweredEvent(player, choice));
                }
                case ALREADY_ANSWERED -> plugin.messages().send(player, MessageKey.GATE_ALREADY_ANSWERED);
                case NOT_LOADED -> plugin.messages().send(player, MessageKey.GATE_TRY_AGAIN);
                case FAILED -> plugin.messages().send(player, MessageKey.GATE_SAVE_FAILED);
            }
        });
    }
}
