# Changelog

## 0.4.0

Moved to ExcellentCrates 7 (the rewrite). ExcellentCrates 6.6.x servers keep using 0.3.1.

- Needs ExcellentCrates 7.x (built against 7.3.0), nightcore 2.17 and Java 25.
- The gate stops every opening that ExcellentCrates 7 starts (crate blocks, crate items held in the hand, the open
  command). New setting `gate.crates`: `all` (default) or `key-crates` (only crates that cost keys).
- Key exchange: a crate is offered when its key requirement holds exactly one key, it has no global or per-player
  cooldown and no selectable rewards. ExcellentCrates 7 no longer checks a crate permission, so neither does the
  exchange.
- Chances follow the version 7 roll: a reward's weight over the weights of the rewards the player can win. With
  `pricing: rarity` the price comes from the chance of winning any reward of that rarity.
- An exchanged reward still counts towards its win limits and cooldowns.

## 0.3.1

Bedrock players could get stuck: the crate pushed them back and the age question menu, opened one tick later, never
appeared on their screen (Geyser), so they could never answer.

- The question menu now opens a few ticks after the stopped opening: new setting `gate.question-delay-ticks`
  (default 10, half a second; 1 to 200).
- A chat line with a clickable link is shown at the same time, and the new command `/agequestion` (permission
  `crateagegate.question`, everyone by default) opens the question for a player who has not answered.
- New text `gate.question-link` in `messages.yml`. Existing files keep working; missing entries use the defaults.

## 0.3.0

Rarity pricing for the key exchange.

- New setting `exchange.pricing`: `chance` (default, unchanged prices) or `rarity`. With `rarity` a reward costs
  what it takes on average to roll its rarity, so every reward of one rarity has the same price (with rarities 70 / 25 / 5
  at a multiplier of 1.0: 2, 4 and 20 keys). `cost-multiplier` and `max-cost` apply as before.
- Existing `config.yml` files keep working; a missing `pricing` means `chance`.

## 0.2.0

Key exchange menus fixed and restyled.

- Fixed: `/keyexchange` showed every crate as a plain "Chest" (the base item). ExcellentCrates' crate item carries no
  display name, so crates are now shown with the material of their item plus their own name, description and number of
  rewards.
- New look for the crate, reward and confirm menus: striped awning on the top row, frame and dark backdrop, a title icon
  in the top row, buttons in the bottom row, 28 icons per page (was 45), colours and lore in the style of the AuMenus
  menus. All texts are in `messages.yml`.
- Reward icons now show the reward's chance in percent next to the key cost. New texts: `exchange.banner-name`,
  `exchange.banner-lore`, `exchange.crate-name`; the placeholders `<rewards>` (crate lore) and `<chance>` (reward lore)
  are new. Existing `messages.yml` files keep working; missing entries use the new defaults and are named in the log.
- No change to `config.yml`, prices or the exchange rules.

## 0.1.0

First version.

- Age question before a player's first crate opening (ExcellentCrates), asked once and stored in SQLite.
- Players who answer "under 18" cannot open crates; they can use the key exchange (`/keyexchange`).
- Staff command `/crateagegate` (info, set, reset, reload).
- API for other plugins: the `CrateAgeGateApi` service and the `AgeAnsweredEvent`.
