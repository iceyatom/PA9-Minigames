# PA9 Minigames

A **Fabric mod** for **Minecraft Java Edition 26.4** that collects minigames in one place. Open
**PA9 Minigames** from the pause menu to see the list of available minigames, then click one to
change its settings.

| Minigame | What it does |
|---|---|
| [Surprise Drops](#surprise-drops) | Every item drop becomes a randomly assigned item in a random quantity. |
| [Random Inventory](#random-inventory) | At a set interval, every player's inventory is overwritten with random items in random amounts. |
| [TikTok Live](#tiktok-live) | Gifts sent on a TikTok live stream run Minecraft commands, flip and stretch your screen, or drop a nuke on you. |

## Requirements

| Item | Version |
|---|---|
| Minecraft | Java Edition 26.4 |
| Fabric Loader | 0.20.0+ |
| Fabric API | 0.169.4+26.4 or later for Minecraft 26.4 (in `.minecraft/mods/`) |
| Java | 25 (for building) |
| Mod Menu | optional — adds a gear shortcut to the minigame list |

## Install

1. Install Fabric Loader 0.20.0+ for Minecraft 26.4 via the Fabric installer.
2. Put **Fabric API 0.169.4+26.4** (or later for Minecraft 26.4) in `.minecraft/mods/`, or in the
   server's `mods/` folder.
3. Put **`pa9-minigames - 26.4 - 1.0.0.jar`** (from `build/libs/`) in the same folder. If you used the
   mod under its old name, delete the `surprise-drops` jar: the two can't run together.
4. (Optional) add Mod Menu.
5. Launch the `fabric-loader-26.4` profile.

Surprise Drops and Random Inventory run on the server (including the built-in server in single-player). On a
dedicated server the mod **must be installed on the server**; it is optional on clients, which only
need it to open the settings screens. Players without the mod can still join and see the
replaced drops normally. TikTok Live is the opposite: it runs in the client of the player who hosts
the world, and does nothing on a dedicated server.

## Use

Click the **PA9 Minigames** button in the bottom-left corner of the pause menu (or Mod Menu's gear)
to open the list of minigames. Each row shows the minigame and, while you are in a world, whether it
is ON or OFF. Scroll if the list is longer than the screen, and click a row to open that minigame's
settings. **Done**, **Cancel** or Esc brings you back to the list.

## Surprise Drops

Surprise Drops replaces every item drop with a randomly assigned item in a randomly rolled quantity.
Each loot table (a block, a mob, a chest, a fishing catch) is permanently assigned one replacement
item. Every time that table pays out, the minigame swaps the result for that item, keeping the
vanilla quantity and multiplying it by a fresh random value between a configurable minimum and
maximum. A multiplier of 1 keeps the normal vanilla amount.

Example: with a multiplier range of 1–1,000, breaking Stone might always drop Diamonds, but one
break yields 3 Diamonds and the next yields 740. A **Shuffle** button re-rolls every assignment at
once.

Built from `PA9 Surprise Drops SRS.pdf` (SRS v1.0). FR/NFR/PKT/TC IDs in the source refer to that
document.

- **How drops change** — while Surprise Drops is ON, whenever a loot table rolls items, the whole result
  is replaced by that table's assigned item. The base quantity is the total the vanilla roll
  produced (a Zombie dropping 2 Rotten Flesh has a base of 2), multiplied by a random whole number
  from your range, rolled fresh for every drop. If the vanilla roll produced nothing (a leaf block
  that drops no sapling), nothing is added, so vanilla drop chances and Fortune/Looting still decide
  *whether* something drops.
  The total is split into normal stacks (150 Diamonds → 64 + 64 + 22). Items that can't stack
  (tools, armor) are capped at `max_unstackable_count` (default 64) so a big roll can't flood the
  world with entities.
- **Survival items only** — by default only items a survival player can obtain are chosen. Spawn
  eggs, bedrock, spawners, trial spawners, vaults, infested blocks, petrified oak slab, player
  heads, farmland, dirt path, test blocks and other creative/command-only items never drop. Turn
  this off per world with the **Survival items only** button in the config screen or
  `/surprisedrops survivalitems false`. Changing it always reshuffles the seed (after a
  confirmation in the screen), because the set of possible items is different.
- **Items that need data** — maps, potions and similar items are created the way vanilla makes
  them, so they work:
  - an explorer map (village, treasure, mansion, trial chambers and so on) points to the nearest
    matching structure. If none is in range (for example in the Nether), it drops as an Empty Map;
  - a Map is a fresh map of the area where the drop happened;
  - potions, splash potions, lingering potions and tipped arrows get a random brewable potion;
  - an Enchanted Book gets a random enchantment, and Suspicious Stew a random effect.

  All stacks from one drop share the same map, potion or enchantment.
  Explorer maps from the same area are the same map for 30 seconds, so explosions don't freeze the game.
  In a TikTok Live nuke, a map that isn't from the last 30 seconds drops as an Empty Map.
- **Categories** — every loot table falls into one of four categories, each with its own toggle:
  **Blocks** (block drops), **Mobs** (entity drops), **Containers** (chest, barrel, vault and other
  container loot) and **Other** (fishing, archaeology, villager gifts, piglin bartering and
  everything else). A category that is OFF drops vanilla loot. Loot tables added by datapacks and
  other mods are classified the same way.
- **Turn it on and off** — use the master toggle in the config screen, or run
  `/surprisedrops enable` / `/surprisedrops disable`. A brief message above the hotbar confirms the
  change ("Surprise Drops: ON"). While OFF, all drops are exactly vanilla.
- **Open the config screen** — click **Surprise Drops** in the PA9 Minigames list, or bind "Open
  Surprise Drops settings" in Options → Controls to go straight there (unbound by default, or set
  `open_config_keybind` in the config). The screen has:
  - the **master toggle**;
  - **Minimum** and **Maximum multiplier** fields — whole numbers from 1 to 10,000, minimum ≤
    maximum. An invalid entry turns red and disables **Done** until fixed. Above 1,000 a warning
    appears that very large multipliers can create many item entities and hurt performance; you can
    still save;
  - one toggle per **category**;
  - the **Survival items only** toggle. Changing it shows a warning, locks the seed field, and asks
    for confirmation on **Done** because a new random seed is picked;
  - the **world seed** field (see below) and the **Shuffle** button;
  - **Loot Tables**, **Done** (applies and saves immediately) and **Cancel**.

  **Loot Tables** opens a scrollable list of every loot table Surprise Drops can change and the
  item it currently drops under this world's seed, with the item's icon (hover for its tooltip) and
  its category. A category that is OFF is marked in orange. Type in the search box to filter by
  loot table (`stone`, `zombie`), item name or ID (`diamond`) or category (`mobs`). Any player can
  view the list; it refreshes on its own after a Shuffle or settings change. It shows the
  *assigned* item: an explorer map with no structure in range still drops as an Empty Map.

  Only operators (permission level 2) or the single-player host can change settings. Everyone else
  sees the screen read-only.
- **Seeds and Shuffle** — the seed shuffles the whole item pool, and the loot tables (in
  alphabetical order) take items from it one after another, so **every loot table drops a
  different item** and as many items as possible appear. There are about 1,450 loot tables and
  about 1,530 survival items, so roughly 80–90 items are left out of any one world; which ones
  depends on the seed. Assignments are not stored one by one: the same seed always gives the same
  assignments, across restarts and between players. Type a number or any text into the seed
  field (text is turned into a number, like vanilla world seeds) to reproduce a known set of
  assignments; leave it blank to keep the current seed.
  **Shuffle** asks for confirmation, then picks a new random seed and shows it in chat (click it to
  copy). It only affects future drops: items already dropped and chests already generated don't
  change, and the multiplier range and toggles stay as they are.
  Adding or removing mods or datapacks that add items or loot tables can change assignments,
  because the shuffle runs over a different list.
- **What is never changed** — only loot-table output is replaced. Player death drops, items you
  drop or throw, the contents of a broken chest, and experience orbs are never touched. Mob
  equipment and villager trades always stay vanilla. A drop that holds stored items, such as a
  filled shulker box, is left as-is so its contents aren't lost. Loot from commands such as `/loot`
  is an ordinary loot roll and *is* replaced.
- **Containers** — container loot is generated through the normal vanilla fill, so existing items
  are never overwritten. If a big roll needs more slots than the container has free, the extra
  items are discarded.
- **Commands** — all need permission level 2 (the single-player host may always use them):
  - `/surprisedrops enable` / `disable`
  - `/surprisedrops shuffle [seed]` — new random seed, or set a specific number/text seed
  - `/surprisedrops multiplier <min> <max>`
  - `/surprisedrops survivalitems <true|false>` — turn Survival items only on or off; picks a new
    random seed
  - `/surprisedrops reload` — re-reads the config file without a restart
  - `/surprisedrops lookup <loot table>` — shows the assigned item, category and current range,
    e.g. `/surprisedrops lookup minecraft:blocks/stone`
- **Safety** — if replacing a drop ever throws an error, that roll falls back to vanilla, a warning
  is logged and operators are told in chat. After three failures in a row Surprise Drops switches
  itself off until the server restarts.

Works in survival, creative and adventure, in every difficulty, in single-player and on servers.

### Settings and the config file

Each world saves its own settings (on/off, seed, multiplier range, category toggles and survival
items only), so every
world keeps its own assignments. The first time the mod loads in a world it picks a random seed.
Worlds and config files from when the mod was called PA9 Surprise Drops keep working unchanged.

`config/surprisedrops.toml` holds the **defaults for new worlds** plus options with no button in
the screen. Edit it and run `/surprisedrops reload` to apply changes.

| Option | Default | Description |
|---|---|---|
| `enabled_default` | `true` | Whether Surprise Drops starts ON in a new world. |
| `multiplier_min` | `1` | Default minimum multiplier (1–10000, ≤ `multiplier_max`). |
| `multiplier_max` | `1` | Default maximum multiplier (1–10000). The default of 1 keeps every vanilla quantity until you raise it. |
| `affect_blocks` | `true` | Randomize block drops. |
| `affect_mobs` | `true` | Randomize mob drops. |
| `affect_containers` | `true` | Randomize chest, barrel, vault and other container loot. |
| `affect_other` | `true` | Randomize fishing, archaeology, gifts, bartering and other loot. |
| `max_unstackable_count` | `64` | Cap on the count for items that can't stack (1–1000). |
| `excluded_items` | technical items | Item IDs that can never be chosen: command blocks, structure blocks, jigsaw, barrier, light, structure void, debug stick, knowledge book. |
| `survival_items_only` | `true` | Default for new worlds: only choose items a survival player can obtain (no spawn eggs, bedrock, spawners, infested blocks, test blocks, etc.). |
| `open_config_keybind` | `"unbound"` | Default key for the config screen, e.g. `"key.keyboard.o"`. Also rebindable in Controls. |
| `debug_logging` | `false` | Write each replacement (table, item, multiplier, stack count) to the log. Development use only. |

## Random Inventory

Every time the interval runs out, the hotbar and the 27 main inventory slots of every affected player
are overwritten with random items in random amounts. **Whatever was in those slots is destroyed.** Armor
and offhand slots are never touched, and neither are chests.

It starts **OFF** in every world. Click **Random Inventory** in the PA9 Minigames list to change:

| Setting | Default | Description |
|---|---|---|
| Random Inventory | OFF | Turns the minigame on or off. |
| Interval (sec) | 60 | Seconds between two fills, from 10 to 3600. |
| Min amount / Max amount | 1 / 64 | Range for the random amount in each slot, from 1 to 64. Items keep their normal stack limit, so there are never more than 16 ender pearls or 1 sword in a slot. |
| Affected game modes | all ON | Whether players in Survival, Creative and Adventure are filled. Spectators never are. |
| Survival items only | ON | Only choose items a survival player can obtain, as in Surprise Drops. |

- **Timer** — the first fill comes one full interval after you turn the minigame on, change the
  interval or load the world. The timer stops while the game is paused or nobody is online. All players
  share it, but each gets different items.
- **Countdown** — for the last 5 seconds, affected players see "Random Inventory in 5, 4, 3..." above the
  crosshair, with a tick each second. It moves up while a TikTok Live gift message is showing. Players without the mod see it as a normal title.
- **Items** — `excluded_items` in `config/surprisedrops.toml` applies here too. Potions, enchanted books
  and similar items work as they do in [Surprise Drops](#surprise-drops), but explorer maps are usually
  Empty Maps, because searching for a structure would freeze the game.
- Random items count as picked up, so fills unlock recipes and can earn advancements.
- A player who is dead at the moment of a fill is skipped until the next one.
- Each world saves its own settings. Only operators (permission level 2) or the single-player host can
  change them.

## TikTok Live

Connect to anyone's TikTok live stream and choose what each gift does: run a Minecraft command, mirror,
flip or stretch your screen for a while, or drop a nuke on you. It works in worlds you host: single-player, or opened
to LAN.

1. In a world, open **PA9 Minigames → TikTok Live**.
2. Type a TikTok username (`name`, `@name` or a profile link) and click **Connect**. The stream must
   be live. You don't need a TikTok account or key.
3. Click **Add Gift**, then type the gift's name as TikTok shows it (`Rose`) and a command
   (`/summon zombie`). Capital letters in the gift name don't matter. For a screen effect, click
   **Command** until it shows the effect you want, then type how many seconds it lasts.
4. Click **Test** to try a line without a real gift, then go back to the game.

- **Gift lines** — each line has:
  - the **action** — **Command**, one of the screen effects below, or **Nuke**;
  - an optional **description** — text shown under the notification, so viewers can see what the gift
    does: "Alex / sent Rose! / to spawn a creeper". Leave it blank to show nothing;
  - **Notify** — ON shows who sent the gift in the middle of the screen and plays a note block bell
    when the action happens;
  - **Per gift** or **Per combo** — for a combo such as Rose x10, **Per gift** does the action 10 times
    and **Per combo** does it once, when the combo ends;
  - **Test** and **Remove**.

  Two lines can use the same gift; both happen. Gifts that aren't in the list do nothing. **Last gift**
  shows the latest gift on the stream, which helps with finding a gift's exact name.
- **Commands** — run as you, where you are standing, with operator permission even if cheats are off.
  You can use `{user}` (the sender's username), `{gift}` (the gift's name) and `{count}` (gifts in the
  combo; for a **Per gift** line, how many so far). Symbols that mean something in commands are
  removed from names, so a viewer can't change what your command does.
- **Screen effects** — **Mirror** flips the world left to right, **Upside Down** flips it top to bottom,
  and **Stretch** makes everything look twice as wide, like a stretched resolution. Each line sets how
  long its effect lasts, from 0.1 to 3600 seconds. Different effects can be on at once. Another gift
  for an effect that is already on adds its time, so with **Per gift** a Rose x10 lasts 10 times as
  long. The HUD, chat and menus stay normal, and the time stops while the game is paused. Only the
  host sees the effects. They end when you leave the world.
- **Nuke** — the screen flashes black and cuts to a film of a yellow and black bomb falling out of the sky
  onto your player. It explodes like 20 TNT, the screen flashes black again, and back in first person
  you die, even in creative mode or with a totem. It lasts about 8 seconds; you can't move or be hurt
  until the end.
  - **Kills: Only me** or **Everyone** — Everyone kills every player in the world, wherever they are. Other
    players don't see the film, and the explosion can hurt them if they are close.
  - The explosion destroys blocks for good. The bomb lands on the surface above or below you, or right on
    you in the Nether. Items you drop follow the `keepInventory` game rule.
  - Other gifts wait until it is over. **Clear Queue** calls off a nuke that hasn't landed yet.
- **Queue and cooldown** — commands and effects happen one at a time in the order the gifts arrived, with the
  cooldown (0 to 3600 seconds) between them. The queue waits while the game is paused or you are dead. **Clear Queue**
  throws away everything that is waiting, ends the screen effects and calls off a falling nuke. The notification appears when the
  action happens, so it can lag
  behind the gift when the queue is long.
- **Connection messages** — chat tells you when the mod is connecting, connected, or couldn't connect
  (unknown user, not live, too many connections), and when the stream ends. If the connection drops, it
  tries again up to five times, waiting 5 to 60 seconds. Gifts sent while it is disconnected are
  missed. Leaving the world disconnects and clears the queue.
- **Settings** — the username, cooldown and gift lines are shared by every world and saved in
  `config/pa9-tiktok-live.json` when you close the screen.

TikTok has no official way to read gifts. The mod uses the unofficial
[TikTokLiveJava](https://github.com/jwdeveloper/TikTokLiveJava) library, which gets permission to
connect from a third-party server (Euler Stream) with a limit per internet address. It can stop working
when TikTok changes something, until the library is updated (`tiktok_live_java_version` in
`gradle.properties`).

## Build from source

```bash
cd PA9-Minigames     # the cloned repo folder
java -version        # must report 25
gradlew.bat build    # Windows (./gradlew build on macOS/Linux)
# Output: build/libs/pa9-minigames - 26.4 - 1.0.0.jar
```

Minecraft 26.x ships unobfuscated, so the code uses official Mojang names and the build declares
no `mappings` dependency. Unit tests for the assignment, multiplier and stack-splitting logic
(`SurpriseDropsHelper`), for Random Inventory's timer and settings, and for TikTok Live's combos, queue, effect timers, nuke timing, names and settings, run as part of
`build`.

The jar bundles TikTokLiveJava, DepenDance and Java-WebSocket (MIT) and Protocol Buffers (BSD-3-Clause).

The nuke's model and texture come from `tools/make_nuke_model.py` (Python with Pillow). Run it again
after changing it.

### Add a minigame

Put its code in its own package next to `surprisedrops`, start it from `PA9Minigames` and
`PA9MinigamesClient`, then add an entry to `Minigame.ALL` and its name and description to
`en_us.json`. The list screen picks it up from there.

## License

MIT
