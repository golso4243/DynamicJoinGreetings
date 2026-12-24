# Changelog

All notable changes to Dynamic Join Greetings are documented here.

## [2.0.0+26.3] - 2026-12-24

### Added

- Calendar themes for four seasons, two holiday periods, and ten holiday dates.
- 490 bundled greetings: 90 first-time and 400 returning, including the original 60 ordinary messages.
- Theme modes `AUTO`, `MANUAL`, and `OFF`, plus timed overrides such as `30m`, `6h`, and `2d`.
- Message modes `REPLACE`, `MIX`, and `APPEND`.
- Placeholders `{theme}`, `{season}`, `{year}`, `{month}`, `{day}`, `{date}`, `{next_theme}`, and `{days_until_next_theme}`.
- Operator commands for listing, previewing, enabling, disabling, and testing themes.
- Configuration migration from version 1 to version 2.
- Custom theme directory for server-specific events.

### Changed

- Fresh installations start in `AUTO` with timezone `America/Chicago`.
- Upgraded version 1 configurations migrate to version 2 with themes `OFF` so live greeting behavior stays unchanged until an operator opts into `AUTO`.
- Theme evaluation uses the configured timezone at actual delivery time, including delayed greetings that cross midnight.
- Preview, status, calendar, and testdate queries no longer consume live or simulation selection state.

### Compatibility

- Minecraft 26.3
- Fabric Loader 0.20.1 or newer
- Fabric API 0.170.0+26.3
- Java 25

## [1.0.5+26.3] - 2026-12-24

### Changed

- Updated the mod for Minecraft 26.3.
- Updated Fabric Loader, Fabric Loom, Gradle, and Fabric API for Minecraft 26.3.
- Updated bundled Placeholder API to 3.2.0+26.3.
- Existing-player import now scans `players/data` instead of `playerdata`.

### Compatibility

- Minecraft 26.3
- Fabric Loader 0.20.1 or newer
- Fabric API 0.170.0+26.3
- Java 25

## [1.0.4+26.2] - 2026-09-09

### Fixed

- Added the complete advertised default catalog of 10 first-time greetings and 50 returning-player greetings.

### Changed

- Moved the generated default configuration into a bundled JSON resource for easier maintenance.
- Added regression tests for default message counts and unique message IDs.

## [1.0.3+26.2] - 2026-09-09

### Changed

- Replaced the mod icon with original, manually created artwork.
- Prepared the project for its first Modrinth release.
- Retained native Minecraft component delivery through the bundled Placeholder API.

## [1.0.2+26.2] - 2026-09-09

### Fixed

- Fixed greetings, previews, and simulations failing to appear on servers containing Fabric Essentials Message API.
- Fixed system-chat packet encoding failures caused by incompatible Adventure library versions.

### Changed

- Replaced Adventure Platform with Placeholder API.
- Messages are now rendered as native Minecraft components.
- Message formatting now uses Placeholder API's Simplified Text Format.
- Updated the release version to identify Minecraft 26.2 compatibility.

### Compatibility

- Minecraft 26.2
- Fabric Loader 0.19.3 or newer
- Fabric API 0.160.0+26.2
- Java 25

## [1.0.1] - 2026-09-09

### Changed

- Lowered the minimum Fabric Loader requirement from 0.19.5 to 0.19.3.
- Verified compatibility with Fabric Loader 0.19.3 and Fabric API 0.160.0+26.2.
- No gameplay or configuration behavior was changed.

## [1.0.0] - 2026-09-09

### Added

- Separate greetings for first-time and returning players.
- Random, no-repeat, and shuffle-bag message selection.
- Weighted messages and optional per-player selection history.
- `{player}` and `{server}` placeholders.
- MiniMessage formatting with safe placeholder insertion.
- Player, broadcast, and combined message audiences.
- Configurable greeting delay.
- Persistent player history with damaged-file recovery.
- Runtime configuration validation and reload support.
- Preview, simulation, status, and reload commands.
- Automated unit tests and GitHub Actions builds.
- Production-style server smoke-test task.
- Embedded Adventure Platform dependency.
- DJG mod icon and complete server-side metadata.

### Commands

- `/joingreetings status`
- `/joingreetings reload`
- `/joingreetings preview first`
- `/joingreetings preview returning`
- `/joingreetings simulate first`
- `/joingreetings simulate returning`
