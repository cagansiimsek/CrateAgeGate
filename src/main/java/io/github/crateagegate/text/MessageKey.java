// SPDX-License-Identifier: GPL-3.0-only
// Copyright (C) 2026 CrateAgeGate contributors
package io.github.crateagegate.text;

/** Every text of the plugin, with its path in {@code messages.yml}. List keys hold several lines (item lore). */
public enum MessageKey {
    PREFIX("prefix"),

    NO_PERMISSION("general.no-permission"),
    PLAYERS_ONLY("general.players-only"),

    GATE_TRY_AGAIN("gate.try-again"),
    GATE_MINOR("gate.minor"),
    GATE_ANSWERED_ADULT("gate.answered-adult"),
    GATE_ANSWERED_MINOR("gate.answered-minor"),
    GATE_SAVE_FAILED("gate.save-failed"),
    GATE_ALREADY_ANSWERED("gate.already-answered"),
    GATE_QUESTION_LINK("gate.question-link"),

    QUESTION_TITLE("question.title"),
    QUESTION_INFO_NAME("question.info-name"),
    QUESTION_INFO_LORE("question.info-lore", true),
    QUESTION_ADULT_NAME("question.adult-name"),
    QUESTION_ADULT_LORE("question.adult-lore", true),
    QUESTION_MINOR_NAME("question.minor-name"),
    QUESTION_MINOR_LORE("question.minor-lore", true),

    EXCHANGE_NOT_ALLOWED("exchange.not-allowed"),
    EXCHANGE_LOADING("exchange.loading"),
    EXCHANGE_NO_CRATES("exchange.no-crates"),
    EXCHANGE_BUSY("exchange.busy"),
    EXCHANGE_CRATES_TITLE("exchange.crates-title"),
    EXCHANGE_REWARDS_TITLE("exchange.rewards-title"),
    EXCHANGE_CONFIRM_TITLE("exchange.confirm-title"),
    EXCHANGE_BANNER_NAME("exchange.banner-name"),
    EXCHANGE_BANNER_LORE("exchange.banner-lore", true),
    EXCHANGE_CRATE_NAME("exchange.crate-name"),
    EXCHANGE_CRATE_LORE("exchange.crate-lore", true),
    EXCHANGE_CRATE_UNAVAILABLE_LORE("exchange.crate-unavailable-lore", true),
    EXCHANGE_CRATE_COOLDOWN_LORE("exchange.crate-cooldown-lore", true),
    EXCHANGE_REWARD_COST_LORE("exchange.reward-cost-lore", true),
    EXCHANGE_REWARD_UNAVAILABLE_LORE("exchange.reward-unavailable-lore", true),
    EXCHANGE_KEYS_NAME("exchange.keys-name"),
    EXCHANGE_KEYS_LORE("exchange.keys-lore", true),
    EXCHANGE_PREVIOUS_NAME("exchange.previous-name"),
    EXCHANGE_NEXT_NAME("exchange.next-name"),
    EXCHANGE_BACK_NAME("exchange.back-name"),
    EXCHANGE_CONFIRM_NAME("exchange.confirm-name"),
    EXCHANGE_CONFIRM_LORE("exchange.confirm-lore", true),
    EXCHANGE_CANCEL_NAME("exchange.cancel-name"),
    EXCHANGE_NOT_ENOUGH_KEYS("exchange.not-enough-keys"),
    EXCHANGE_INVENTORY_FULL("exchange.inventory-full"),
    EXCHANGE_CHANGED("exchange.changed"),
    EXCHANGE_SUCCESS("exchange.success"),
    EXCHANGE_FAILED("exchange.failed"),
    EXCHANGE_GIVE_FAILED("exchange.give-failed"),

    ADMIN_USAGE("admin.usage", true),
    ADMIN_UNKNOWN_PLAYER("admin.unknown-player"),
    ADMIN_INFO("admin.info"),
    ADMIN_INFO_NONE("admin.info-none"),
    ADMIN_DATABASE_ERROR("admin.database-error"),
    ADMIN_SET("admin.set"),
    ADMIN_RESET("admin.reset"),
    ADMIN_RESET_NONE("admin.reset-none"),
    ADMIN_OWN_ANSWER("admin.own-answer"),
    ADMIN_RELOADED("admin.reloaded"),
    STATUS_ADULT("status.adult"),
    STATUS_MINOR("status.minor"),

    BATCH_NOT_ENOUGH("batch.not-enough");

    private final String path;
    private final boolean list;

    MessageKey(String path) {
        this(path, false);
    }

    MessageKey(String path, boolean list) {
        this.path = path;
        this.list = list;
    }

    public String path() {
        return path;
    }

    public boolean isList() {
        return list;
    }
}
