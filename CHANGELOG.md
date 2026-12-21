# Changelog

Every change to Neo-Ledger, newest first. Versions follow the Ledger release the port is based on.

## 1.3.5 update (2026-12-21)

### Fixed
- Servers crashed with a StackOverflowError when a machine such as a Mob Grinding Utils saw belonged to a player that another mod also uses as a fake player. Ledger kept passing the same action back to itself.
- Actions by a real player are no longer credited to a fake player that shares their name and UUID.
- Errors in the logging hooks are skipped instead of crashing the server. A warning is logged, at most once a minute for each place.
- Hooks into Create, Carry On and Portable Mobs are skipped instead of stopping the server when one of those mods changes its code.
- Mods whose players are not normal server players no longer crash the server when they use a container, lectern or dispenser.
- Actions by a player Ledger had never seen join failed to save and held up the database queue.

## 1.3.5 update (2026-12-19)

### Added
- NeoForge 1.21.1: mobs captured and released with Portable Mobs are logged as `mob-capture` and `mob-release`.

### Fixed
- Players who died to fire, `/kill`, the void, suffocation and some other causes were stuck at 0 health and lost their items, because logging the death failed. An error while logging a death can no longer stop the death.
- NeoForge 1.21.1: servers crashed at startup because the cauldron hook used names that only exist in development.

## 1.3.5 update (2026-12-11)

### Versions
- Jars for Forge and NeoForge on every Minecraft version from 1.20.1 to 26.3, one per version group. See [Supported versions](https://alphasuckss.github.io/Neo-Ledger-Docs/versions).
- On Forge 1.21.6 and newer, Kotlin is bundled, so Kotlin for Forge is not needed.

### Added
- New actions: `player-death`, `entity-spawn` (spawn eggs), `entity-tame`, `entity-lost` (pets), `book-edit` and `sign-edit`.
- Pistons, dispensers, fluids, mob griefing and explosions are logged with their cause, and TNT with the player who lit it.
- Rollbacks show a summary and wait for confirmation, run in steps within a time budget, report progress, and can be cancelled or undone. `maxActions` refuses rollbacks that are too large.
- `/ledger lookup`, `/ledger cancel` and `/ledger debug`, simple filter words, dates and short times such as `2h`, and query timeouts.
- Inspect shows what a block holds when it has no history.
- H2, MySQL, MariaDB and PostgreSQL through `[database_extensions]`, as in the Ledger Databases addon.
- Support for Create, Carry On, fake players, FTB Chunks and Open Parties and Claims (claim owners, `claim:` in searches), Sophisticated Backpacks and Storage, and Tensura. Each one is only switched on when its mod is installed.

### Changed
- SQLite runs in WAL mode with separate reader connections, and a time index speeds up searches. Writes are about twice as fast.
- Exposed and konf are relocated inside the jar, so they cannot clash with other mods.

### Fixed
- Joining crashed with some clients (network handshake), and Kotlin failed to load in some setups.
- A large preview could run the server out of memory; it is now refused.
- Note blocks logged the same old and new state, and planting in a flower pot was not logged.
- A fresh SQLite database could crash the server on first start.

## 1.3.5 (2026-12-02)

First release: Ledger 1.3.5 ported from Fabric 1.21 to NeoForge 1.21.1.

### Changed (compared with Ledger 1.3.5 on Fabric)
- Runs on NeoForge 21.1 with Kotlin for Forge instead of Fabric API and Fabric Language Kotlin.
- Permission nodes are checked through NeoForge's permission API (LuckPerms supports it). Without a permission mod they fall back to the same operator levels as before.
- Messages are translated into each player's language on the server, replacing server-translations-api. Players without the mod see the text instead of translation keys.
- Networking channels are optional, so players without a Ledger client mod, and vanilla clients, can join.
- SQLite is shipped as a jar-in-jar library, so NeoForge can use a single copy when another mod brings it too.
- Ledger does nothing outside dedicated servers, as on Fabric.
