# Boss Info

A side panel with every boss on the hiscores, shown with the game's own boss icons.

> **Beta**: Boss Info is new, so some boss info or gear may be missing or wrong. Any feedback is welcome: use
> **Suggestions & feedback** in the panel, or [open an issue](https://github.com/nda-silva/boss-info/issues/new).

- **Boss grid**: every boss in a box, with your kill count in the corner like an item stack. Search by name or by
  the usual abbreviations (`cox`, `tob hm`, `kbd`, `cg`...), or pick a kind of boss: God Wars Dungeon, Wilderness,
  Slayer, Raids, Desert Treasure II, Minigames & challenges, Skilling or Other.
- **Kill count**: click a boss for your kill count, extra counts such as awakened kills, your hiscore rank and
  personal best.
- **General info**: description, location and release date.
- **Path to here**: shows the way to the boss. With Reimagined World Map, Shortest Path or GPS turned on, the route
  appears there; without them, the spot is marked on your world map. Instanced fights lead to their entrance or lobby.
- **Combat and weaknesses**: for each form or phase of the boss, its combat level, hitpoints, max hit, attack styles
  and speed, size and attributes, Slayer requirements, elemental weakness, lowest defence, the full defence table,
  immunities and combat levels.
- **Recommended gear**: the setups from the wiki's strategy guide, laid out like the equipment screen. Pick a
  **style** (the setups the guide lists, such as melee or ranged) and a **tier**: high shows the best item the wiki
  lists for each slot, low the last one listed, mid the one in between. Click a slot to see its other options in
  its row, worse ones on the left and better ones on the right, and click one to use it instead. Your picks become
  that style's **Custom** gear, saved with your settings: the boss opens on it next time, and Reset takes it away.
  Click an item's name to open it on the wiki.
- Buttons to open the boss's wiki page and strategy guide.
- **Suggestions & feedback**: write an idea or report wrong info, and it opens a new issue on this repository with
  your text filled in, for you to check and submit. Nothing is sent from the game.

## Kill counts

Kill counts come from your kill count chat messages, also those RuneLite's Chat Commands plugin has saved, and from
the official hiscores, which Boss Info looks up when you open the panel (at most every 15 minutes). Kill counts below
the hiscore minimum only come from your chat messages, so they appear after your next kill. Personal bests are the
ones the Chat Commands plugin saves.

Kill counts are kept per account (RuneScape profile).

## Settings

- **Show boss names**: names under the icons (three bosses per row), or icons only (four per row)
- **Show kill counts in grid**: the kill count in the corner of each boss
- **Show kill arrow**: a small arrow rising beside a kill count that a kill just raised
- **Look up hiscores**: fill in kill counts from the official hiscores when you open the panel
- **Gear tier**: which tier of gear to show; also changed from the panel. Styles with your Custom gear show it
  instead. The plugin's Reset button removes all Custom gear too.

## Data

Boss information and gear setups come from the [Old School RuneScape Wiki](https://oldschool.runescape.wiki) and
are bundled with the plugin, so it makes no requests to the wiki while you play. Wiki content is licensed under
[CC BY-NC-SA 3.0](https://creativecommons.org/licenses/by-nc-sa/3.0/).

A boss that is newer than the bundled data still shows up, with its icon and kill count, as soon as RuneLite knows
it. To update the data from the wiki:

```
python scripts/build_boss_data.py --cache DIR
```

This writes `src/main/resources/com/bossinfo/bosses.json`; `--cache` keeps the wiki's answers in `DIR` so re-running
only re-parses them (pass `--generated` with the date they were fetched). The bosses, their wiki pages and categories
are listed at the top of the script.

Custom gear is saved under each setup's key, such as `melee-low-level`. When the wiki renames or removes a setup, or
adds one that shifts the numbered ones ("Magic #2"), the script stops rather than lose or mix up players' Custom gear:
give the setups their old keys in `SETUP_KEYS`, or list removed ones in `RETIRED_SETUP_KEYS`, whose keys no new setup
gets. It also prints a line to check for each option it finds in brackets, such as the Masori chaps of "Black d'hide
chaps (Masori chaps if comfortable with the risk)".

## Development

```
./gradlew run
```
