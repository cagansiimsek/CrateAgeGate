# CrateAgeGate

A Paper plugin for [ExcellentCrates](https://modrinth.com/plugin/excellentcrates) servers.

- Before a player opens a crate for the first time, a menu tells them that crates give random rewards and are a
  form of gambling, and asks whether they are **18 or older** or **under 18**. The answer is asked **once** and
  stored.
- Players who answered "18 or older" open crates as usual.
- Players who answered "under 18" cannot open crates. Instead they can use the **key exchange** (`/keyexchange`):
  they pick the reward they want and pay keys of that crate. The price is the number of openings they would need on
  average to win that reward.
- A player cannot change their own answer. Staff can (`/crateagegate set`).
- Crate previews stay open for everyone.

The plugin applies to all crates. It makes no network calls, has no telemetry and no update checker.

## Requirements

- Paper 1.21.11 (Java 21)
- ExcellentCrates 6.6.x (tested against 6.6.1) and its library nightcore

## Install

1. Put `CrateAgeGate-<version>.jar` into the server's `plugins` folder.
2. Start the server. The plugin creates `plugins/CrateAgeGate/config.yml`, `messages.yml` and `data.db` (the answers).
3. Adjust the two yml files if you like and run `/crateagegate reload`.

## Commands

| Command | Permission | What it does |
|---|---|---|
| `/keyexchange` | `crateagegate.exchange` | Opens the key exchange. |
| `/agequestion` | `crateagegate.question` | Opens the age question for a player who has not answered (the crate also shows a link to it). |
| `/crateagegate info <player>` | `crateagegate.admin` | Shows the stored answer, when it was stored and by whom. |
| `/crateagegate set <player> adult\|minor` | `crateagegate.admin` | Changes the stored answer. |
| `/crateagegate reset <player>` | `crateagegate.admin` | Removes the answer; the player is asked again at their next crate opening. |
| `/crateagegate reload` | `crateagegate.admin` | Reloads `config.yml` and `messages.yml`. |

`info`, `set` and `reset` also work for offline players whose name the server already knows. Every change is written
to the server log with the name of the staff member who made it. A player can never `set` or `reset` their own answer,
not even with `crateagegate.admin` and not through `/execute as`; the console and command blocks can change anyone's
answer.

## Permissions

| Permission | Default | Meaning |
|---|---|---|
| `crateagegate.exchange` | everyone | May use `/keyexchange` (see `exchange.who`). |
| `crateagegate.question` | everyone | May use `/agequestion`. |
| `crateagegate.admin` | operators | May use `/crateagegate`. |
| `crateagegate.bypass` | nobody | Is never asked; crates open normally. |

## Configuration

`config.yml` (every key is explained in the file):

| Key | Default | Meaning |
|---|---|---|
| `gate.enabled` | `true` | `false`: the plugin leaves crate openings alone. |
| `gate.question-delay-ticks` | `10` | Ticks between a stopped opening and the question menu (1 to 200), so players who are still being pushed back (Bedrock) see it. |
| `exchange.who` | `minors` | `minors`: only players who answered "under 18" may use the exchange. `everyone`: all players with the permission. |
| `exchange.pricing` | `chance` | `chance`: a reward's price comes from its own chance. `rarity`: from its rarity's chance, so every reward of a rarity costs the same (see below). |
| `exchange.cost-multiplier` | `1.0` | Multiplies every price (see below). Greater than 0. |
| `exchange.max-cost` | `0` | Highest price in keys; dearer rewards are shown as not available. `0` = no maximum. |
| `exchange.excluded-crates` | `[]` | Crate ids left out of the exchange. |
| `exchange.excluded-rewards` | `[]` | Single rewards left out, as `crate_id:reward_id`. |

A wrong value keeps its default and is named in the server log (file, key and value). `messages.yml` holds every text
the plugin shows (MiniMessage format); a missing or wrong text falls back to the English default and is named in the log.

## The key exchange

1. `/keyexchange` lists the crates. A crate is offered only when all of this is true:
   - every enabled cost option of the crate consists only of key entries, all for the **same** key. A crate that is
     free, costs money in any option, has an empty or broken option, or accepts different keys is shown as not
     available;
   - the crate has **no opening cooldown**. A crate with `OpeningCooldown` enabled is shown as not available with its
     own line, so the exchange can never get around the crate's cooldown or its opening limit (in ExcellentCrates the
     opening limit only works together with the cooldown);
   - the crate's opening does not let the player **pick** rewards (a "selectable" opening);
   - the player has permission to open the crate.
2. Clicking a crate lists its rewards, each with its chance, its price and the number of keys the player has. The menus
   are plain chest menus (they work for Bedrock players too): a striped awning on the top row, a frame, 28 icons per
   page, and the buttons (back, previous, your keys, next) in the bottom row. Crate icons show the crate's item
   material with the crate's own name, description and number of rewards. Colours and wording are in `messages.yml`
   (`exchange.*`).
3. Clicking a reward opens a confirm page. **Confirm** takes the keys and gives the reward right away, the same way an
   opening would give it (items, commands, broadcast, win limits, the crate's reward log). Everything is checked again
   at that moment: the crate's rules above, the price, the keys the player has, whether crate and reward still exist,
   the player's answer.
   - If taking the keys does not take exactly the price, whatever was taken is given back and nothing is given.
   - After the keys are taken there must be a free inventory slot (keys leaving the inventory can free one). If there
     is none, the keys are given back and nothing is given.
   - Once giving the reward has started, the keys are **not** given back, even if giving fails. The player is told
     that staff were informed, and the server log has a warning with the player, crate, reward, price and the error,
     so staff can check by hand.

Rewards the crate would not let the player win at the moment (win limits, reward cooldowns, reward permissions) are not
available in the exchange either. An exchange counts towards a reward's win limits like an opening does, but it is not
an opening: it does not count for crate milestones or opening statistics.

### Price formula

```
price in keys = round up( cost-multiplier × keys per opening × 100 / chance in % ), at least 1
```

Keys per opening is what one opening of the crate costs: the sum of the key entries of a cost option. When a crate has
several cost options, the player chooses which one to pay for each opening, so the cheapest option is used.

The chance is the real chance this player has to win the reward with one opening, worked out the way ExcellentCrates
rolls: only rewards the player can win take part; first a rarity is picked by its weight among the rarities that still
have such a reward, then a reward is picked by its weight within that rarity:

```
chance in % = 100 × (rarity weight / sum of those rarity weights)
                  × (reward weight / sum of the weights of the winnable rewards of that rarity)
```

Rewards left out of the exchange in `config.yml` still count in these sums, because the crate still rolls them.

With `pricing: rarity` the chance in the formula is the chance of rolling the reward's rarity (its weight over the sum
of the weights of the rarities that still have a reward the player can win), so every reward of one rarity has the same
price. The reward icons still show each reward's own chance.

**Example.** A crate costs 1 key per opening and has the rarities common (weight 70), rare (25) and mythic (5). The
mythic rarity holds a single reward. Its chance is 5 %, so with `cost-multiplier: 1.0` it costs 100 / 5 = **20 keys**;
with `1.5` it costs 30 keys. If the crate cost 2 keys per opening, it would cost 40 keys. A reward with a 3 % chance
costs 100 / 3 = 33.3, rounded up to **34 keys**. With `pricing: rarity` every common reward costs 100 / 70 → **2 keys**,
every rare reward 100 / 25 = **4 keys** and every mythic reward **20 keys**.

## API for other plugins

Add `depend` or `softdepend: [CrateAgeGate]` to your `plugin.yml` and use the service:

```java
CrateAgeGateApi api = Bukkit.getServicesManager().load(CrateAgeGateApi.class);
if (api != null) {
    Optional<AgeStatus> status = api.status(player.getUniqueId()); // ADULT, MINOR or empty (no answer / not loaded)
    if (status.isEmpty()) {
        api.openQuestion(player); // shows the question menu
    }
}
```

- `Optional<AgeStatus> status(UUID)` reads the in-memory cache of online players only. It never waits on the database
  and may be called from any thread.
- `void openQuestion(Player)` opens the question menu; it does nothing when the player already answered. Main thread
  only.
- `AgeAnsweredEvent` (a `PlayerEvent`) is fired on the main thread after a player answered the question and the answer
  was saved. It is not fired for staff changes, and not when the player left the server before the save finished (the
  answer is stored all the same).

## Building

```
./gradlew build
```

The jar is written to `build/libs/`. The build downloads Paper's API from PaperMC's repository, ExcellentCrates 6.6.1
from Modrinth's Maven endpoint (`maven.modrinth:excellentcrates:6.6.1`) and nightcore from its author's repository
(`su.nightexpress.nightcore:main:2.16.6`); both are compile-only and are not bundled.

## Limits

- **A self-declared age is not age verification.** The plugin only asks; anybody can click either button.
- The plugin **does not make a server legally compliant** with any law or rule anywhere. Server owners alone are
  responsible for following the law where they and their players are, and for following Mojang's usage rules
  (Minecraft EULA and Usage Guidelines).
- Only ExcellentCrates crates are covered. Other plugins that hand out random rewards are not.
- For crates that use a GUI (spinner) opening animation, ExcellentCrates may roll only from the rarities configured
  for that animation. The plugin cannot see that setting through ExcellentCrates' public API, so for such crates the
  price follows the crate's own rarity weights and can differ from the animation's real chance.
- Reward items that do not fit into the inventory are dropped at the player's feet, exactly as in a normal opening.
- Crates whose opening lets the player pick rewards ("selectable" openings) are recognised through ExcellentCrates'
  opening settings and left out of the exchange. A crate that uses a custom opening type from another add-on that works
  the same way cannot be recognised; leave such a crate out with `exchange.excluded-crates`.
- The gate works by cancelling ExcellentCrates' crate-opening event (again at the latest normal priority, `HIGHEST`).
  Another plugin that un-cancels that event after that (for example at `MONITOR`, which Bukkit advises against) can
  still let a player open a crate. The plugin cannot prevent that.

## Licence

GNU General Public License v3.0, see [LICENSE](LICENSE).

Copyright (C) 2026 CrateAgeGate contributors
