# Dynamic Join Greetings

Dynamic Join Greetings is a server-side Fabric mod that sends configurable messages when players join a Minecraft server.

Version 2.0.0 adds calendar themes, seasonal and holiday catalogs, timed overrides, and safe migration from the 1.x configuration format. The mod remains server-only.

## Features

- Separate first-time and returning-player message pools
- Persistent UUID-based player history
- Automatic migration of players from existing Minecraft player data
- Weighted random, no-repeat, and shuffle-bag selection
- Per-player or server-wide selection history
- Configurable message delay
- Player-only, broadcast, or combined audiences
- Multi-line messages with Simplified Text Format
- Calendar themes for seasons, holiday periods, and holiday dates
- `AUTO`, `MANUAL`, and `OFF` theme modes plus timed overrides
- `REPLACE`, `MIX`, and `APPEND` theme blending
- Safe placeholders, including date and theme values
- Live configuration reloads
- Preview, simulation, status, calendar, and testdate commands
- Automatic recovery from damaged player-history files

## Requirements

- Minecraft Java Edition 26.3
- Fabric Loader 0.20.1 or newer
- Fabric API 0.170.0 or newer for Minecraft 26.3
- Java 25

Placeholder API is bundled inside the mod and does not need to be installed separately.

## Installation

1. Install Fabric Loader on the server.
2. Install Fabric API.
3. Place the Dynamic Join Greetings JAR in the server's `mods` folder.
4. Start the server.
5. Edit the generated configuration:

```text
config/dynamic-join-greetings.json
```

6. Apply changes with:

```text
/joingreetings reload
```

Clients do not need to install Dynamic Join Greetings.

## Fresh installs and upgrades

Fresh installations write configuration version 2 and start with:

- `themes.mode`: `AUTO`
- `themes.timezone`: `America/Chicago`
- all category switches enabled
- `fallbackToDefault`: `true`
- `messageMode`: `REPLACE`
- `themedMessageChance`: `0.75`
- `manualTheme`: `christmas_day` as an inactive preference

When a version 1 file is found, the original bytes are backed up to `config/dynamic-join-greetings.json.v1.bak` if that backup does not already exist. Existing values, pools, IDs, weights, audiences, delay, server name, selection settings, and unknown fields are preserved. Missing version 2 settings are added, and `themes.mode` is set to `OFF` so live greetings stay the same until you opt in:

```text
/joingreetings theme auto
```

A malformed primary configuration is left intact. Greetings stay disabled until the file is repaired and reloaded. Future `configVersion` values are never downgraded.

## Directory tree

```text
config/dynamic-join-greetings.json
config/dynamic-join-greetings.json.v1.bak
config/dynamic-join-greetings/theme-state.json
config/dynamic-join-greetings/seeded-themes.json
config/dynamic-join-greetings/themes/seasons/
config/dynamic-join-greetings/themes/holidays/
config/dynamic-join-greetings/themes/custom/
```

Bundled themes are copied once. Later edits and intentional deletions survive restarts. New bundled files can be installed once if they were never seeded. Existing paths are never overwritten.

## Configuration

The generated configuration contains 10 first-time greetings and 50 returning-player greetings, plus the themes object. Theme files live in the directories above and are discovered recursively.

### General settings

| Setting | Default | Description |
|---|---|---|
| `configVersion` | `2` | Configuration format version. |
| `enabled` | `true` | Hard gate for all automatic greetings. |
| `serverName` | `Minecraft Server` | Value used for `{server}`. |
| `delayTicks` | `40` | Delay before delivery. Valid range: `0–1200`. |

### Theme settings

| Setting | Default | Description |
|---|---|---|
| `themes.mode` | `AUTO` on fresh installs, `OFF` after a v1 upgrade | `AUTO`, `MANUAL`, or `OFF`. `OFF` disables themes only. |
| `themes.timezone` | `America/Chicago` | Zone used for calendar dates and local midnight. |
| `themes.manualTheme` | `christmas_day` | Theme used while `MANUAL` is active. |
| `themes.seasonsEnabled` | `true` | Enables `SEASON` themes. |
| `themes.holidaysEnabled` | `true` | Enables `HOLIDAY` themes. |
| `themes.customEventsEnabled` | `true` | Enables `CUSTOM` themes. |
| `themes.fallbackToDefault` | `true` | Uses ordinary greetings when a themed pool is unavailable. |
| `themes.messageMode` | `REPLACE` | Global `REPLACE`, `MIX`, or `APPEND`. |
| `themes.themedMessageChance` | `0.75` | MIX chance from `0.0` to `1.0`. |

A theme file requires `id`, `displayName`, `enabled`, `category`, `priority`, and `schedule`. Optional `messageMode` and `themedMessageChance` inherit the global values when omitted. Optional `firstJoin` and `returningJoin` sections contain `enabled` and `messages`. Audience is inherited from the matching ordinary pool.

### Selection modes

| Mode | Behavior |
|---|---|
| `RANDOM` | Weighted random selection. |
| `NO_REPEAT` | Weighted selection that always avoids an immediate repeat when possible. |
| `SHUFFLE_BAG` | Uses every entry once before refilling. |

| Setting | Default | Description |
|---|---|---|
| `selection.mode` | `SHUFFLE_BAG` | Selection algorithm. |
| `selection.avoidImmediateRepeats` | `true` | Prevents an immediate repeat when possible. |
| `selection.rememberPerPlayer` | `true` | Independent history per player when `true`. |

Selection state is held in memory and resets when the server restarts or the configuration reloads. Player first-join history remains persistent.

### Message pools

| Setting | Description |
|---|---|
| `enabled` | Hard gate for this ordinary pool. |
| `audience` | `PLAYER`, `BROADCAST`, or `BOTH`. |
| `messages` | Selectable entries with unique `id`, positive finite `weight`, and one or more non-blank `lines`. |

## Calendar and precedence

Theme evaluation uses one instant and the configured timezone at delivery time. Delayed greetings that cross midnight use the date at delivery.

Supported schedules, inclusive at both ends:

- `FIXED_DATE` with numeric `month` and `day`, yearly. February 29 matches leap years only.
- `ANNUAL_RANGE` with `MM-DD` `start` and `end`, yearly. Ranges may wrap New Year. Winter `12-01` through `02-29` ends on February 28 in common years.
- `WESTERN_EASTER` for Gregorian Easter Sunday.
- `NTH_WEEKDAY` with `month`, uppercase `weekday`, and `ordinal` 1–5. Missing fifth weekdays are skipped.
- `DATE_RANGE` with ISO `start` and `end`. One-day ranges are allowed. Reversed dates are rejected. These ranges do not recur.

Precedence:

1. Global `enabled` and the matching ordinary pool's `enabled` flag remain hard gates.
2. A valid unexpired timed override wins over the saved mode, including `OFF`.
3. `OFF` uses ordinary greetings.
4. `MANUAL` ignores the schedule but still respects enabled flags and category switches.
5. `AUTO` selects the highest priority match, breaking ties by ascending theme ID.
6. If no theme matches, ordinary greetings are used.

Bundled priorities are seasons `10`, holiday periods `50`, and holiday dates `100`. A custom priority of `200` wins over Christmas.

The next-theme query reports the next actual change of winning theme, including a return to Default. Hidden lower-priority starts and MIX rolls are not treated as changes. The search horizon is 400 local days. `{days_until_next_theme}` uses local date differences, including `0` for later today. If no transition is known, the next theme is `None` and the day count is empty.

## Message modes

- `REPLACE` selects one themed entry and ignores chance.
- `MIX` draws once per greeting. At `0` the ordinary pool is always used. At `1` the themed pool is always used.
- `APPEND` selects one ordinary entry and then one themed entry, preserving line order.

If a themed pool is unavailable and `fallbackToDefault` is `true`, one ordinary entry is used. If fallback is `false`, an unavailable themed selection is suppressed. `APPEND` still sends its ordinary part once.

## Placeholders

| Placeholder | Replacement |
|---|---|
| `{player}` | Joining or previewing player's current username |
| `{server}` | Configured `serverName` |
| `{theme}` | Active theme display name, or `Default` |
| `{season}` | Northern Hemisphere meteorological season |
| `{year}` | Local year |
| `{month}` | English month name |
| `{day}` | English weekday name |
| `{date}` | Date such as `December 24, 2026` |
| `{next_theme}` | Next winning theme display name, or `None` |
| `{days_until_next_theme}` | Local day count until that change, or empty |

Placeholder values are inserted literally in one pass and escaped before message parsing. Unknown placeholders are left unchanged.

## Message formatting

Message lines use [Placeholder API's Simplified Text Format](https://placeholders.pb4.eu/user/text-format/). Interactive click and hover tags should only be added to trusted messages.

## Commands

All commands require vanilla permission level 2 (`GAMEMASTERS`) or higher. Status, reload, and theme queries work from the console. Preview commands stay private.

| Command | Description |
|---|---|
| `/joingreetings status [page]` | Shows configuration, theme, and diagnostic details. |
| `/joingreetings reload` | Validates and reloads the complete configuration. Invalid reloads keep the last good snapshot. |
| `/joingreetings preview first` | Privately previews the effective first-time greeting. |
| `/joingreetings preview returning` | Privately previews the effective returning greeting. |
| `/joingreetings simulate first` | Simulates the first-time workflow without changing player history. |
| `/joingreetings simulate returning` | Simulates the returning workflow without changing player history. |
| `/joingreetings theme list [page]` | Lists loaded themes. |
| `/joingreetings theme current` | Shows the current theme decision. |
| `/joingreetings theme set <id>` | Permanently selects a theme in `MANUAL` mode. |
| `/joingreetings theme set <id> <duration>` | Temporarily forces a theme. Examples: `30m`, `6h`, `2d`. |
| `/joingreetings theme auto` | Restores calendar selection and cancels any temporary override. |
| `/joingreetings theme off` | Disables themes and cancels any temporary override. |
| `/joingreetings theme enable <id>` | Enables a theme and saves the file. |
| `/joingreetings theme disable <id>` | Disables a theme and saves the file. |
| `/joingreetings theme preview <id> [first\|returning]` | Privately previews one theme, including disabled themes. Default pool is returning. |
| `/joingreetings theme calendar [page]` | Lists upcoming effective transitions. |
| `/joingreetings theme testdate <yyyy-MM-dd>` | Reports the hypothetical `AUTO` winner, competing matches, and tie-breaks. |

If a configuration or theme file changed on disk, mutation commands ask you to reload instead of overwriting the pending edit.

## Safe editing and rollback

1. Stop or leave the server running, then edit JSON files as UTF-8.
2. Run `/joingreetings reload`.
3. If reload fails, the previous snapshot stays active. Repair the file and reload again.
4. To roll back a version 1 upgrade, restore `dynamic-join-greetings.json.v1.bak` and reinstall the previous JAR if needed.
5. To disable one holiday, run `/joingreetings theme disable halloween` or set `"enabled": false` in that theme file.
6. After testing a forced theme, run `/joingreetings theme auto`.

Do not manually edit `players.json` while the server is running. World UUID history is stored separately and is not part of theme migration.

## Custom theme example

Copy [docs/examples/stonehaven_yuletide.json](docs/examples/stonehaven_yuletide.json) to:

```text
config/dynamic-join-greetings/themes/custom/stonehaven_yuletide.json
```

That example uses id `stonehaven_yuletide`, category `CUSTOM`, priority `200`, and `DATE_RANGE` `2026-12-20` through `2026-12-25`. It reminds players about the tree near Pumpkin Tower and opening gifts on Christmas Day. Keep custom examples out of the bundled catalog unless you intend to ship them.

## Player history

Player UUIDs are stored separately for each world:

```text
<world>/dynamic-join-greetings/players.json
```

When the mod is first installed on an existing server, it scans:

```text
<world>/players/data
```

Existing player UUIDs are imported as returning players.

If `players.json` becomes malformed or uses an unsupported schema version:

1. The damaged file is renamed to a timestamped `.bak` file.
2. History is rebuilt from Minecraft's existing player data.
3. The server continues starting normally.

## Building from source

### Windows

```powershell
.\gradlew.bat clean build
```

### Linux or macOS

```bash
./gradlew clean build
```

Built JARs are placed in `build/libs`. Run the automated test suite with `.\gradlew.bat clean test`.

Live-server checks that were not automated are listed in [docs/MANUAL_CHECKS.md](docs/MANUAL_CHECKS.md).

## License

Dynamic Join Greetings is licensed under the MIT License.
