# Neo-Ledger

![Neo-Ledger](media/neo-ledger-icon.png)

Neo-Ledger is a port of [Ledger](https://github.com/QuiltServerTools/Ledger) 1.3.5 by QuiltServerTools to Forge and NeoForge, for Minecraft 1.20.1 to 26.3. It is a server-side tool that logs world changes (blocks, items, entities, containers) and can search, preview, roll back and restore them.

This is an unofficial port. Please report problems with it here, not to the Ledger team.

**Documentation: https://alphasuckss.github.io/Neo-Ledger-Docs/**

## What it adds to Ledger
- More logging: player deaths, mobs from spawn eggs, taming, lost pets, book and sign edits, pistons, dispensers, fluids and mob griefing, and who lit the TNT.
- Rollbacks show a summary and wait for you to confirm, run in steps with a progress line, and can be cancelled or undone.
- `lookup`, `cancel` and `debug` commands, simple filter words, and dates or short times such as `2h`.
- SQLite, MySQL, MariaDB, PostgreSQL and H2, with the [Ledger Databases](https://github.com/QuiltServerTools/ledger-databases) settings and drivers built in.
- Support for Create, Carry On, fake players, FTB Chunks, Open Parties and Claims, Sophisticated Backpacks and Storage, and Tensura, on the versions those mods exist for. Each one only switches on when its mod is installed.

## Versions
Every Minecraft version and loader has its own jar, built from its own branch. [Supported versions](https://alphasuckss.github.io/Neo-Ledger-Docs/versions) lists them all.

This branch, `mc/1.20.1-forge`, builds the jar for **Minecraft 1.20.1** on **Forge 47.1.32 or newer**. The same jar also runs on NeoForge 47.1 for 1.20.1.

## Install
Put the jar in the server's `mods` folder. It needs [Kotlin for Forge](https://modrinth.com/mod/kotlin-for-forge) 4.10.0 or newer. Neo-Ledger is server-side only: players don't need it, and vanilla clients can join. It does nothing in single player.

On first start it writes `config/ledger.toml`. Commands, permissions and settings are explained in the [documentation](https://alphasuckss.github.io/Neo-Ledger-Docs/).

## Build
`gradlew build` with JDK 17. The jar is `build/libs/ledger-<version>+forge-1.20.1.jar`. The `-slim` jar beside it leaves out the bundled Exposed, konf and HikariCP classes.

## Layout
The code keeps Ledger's packages, so upstream fixes are easy to carry over. Forge-specific code is in `platform/` and `mixin/platform/`.

| Package | What it does |
|---|---|
| `actions/`, `actionutils/` | The logged action types, how they are rolled back and restored, search parameters, previews. |
| `callbacks/` | Ledger's events, fired by the mixins. `Event` stands in for Fabric API's event class. |
| `commands/` | `/ledger` and its subcommands and parameters. |
| `compat/`, `mixin/compat/` | Support for other mods. |
| `config/` | `ledger.toml` (konf). |
| `database/` | The database (Exposed), its connection (`DatabaseType`), the action queue and caches. |
| `listeners/` | Turns Ledger's events and Forge's player and world events into logged actions. |
| `mixin/` | Hooks into Minecraft that fire Ledger's events. |
| `network/` | Packets for Ledger client mods. |
| `platform/` | Forge glue: permissions, server-side translations, block-break callbacks, `LedgerMixinPlugin` (mixins only on dedicated servers, compat mixins only when their mod is installed). |
| `api/` | The API other mods use: `Ledger.api`, extensions. |

## Changes
See `CHANGELOG.md`.

## License
LGPL-3.0, like Ledger: see `LICENSE.md` and `LICENSE-GPL.txt` (the GPL text the LGPL builds on). Ledger is by Potatoboy9999 and the QuiltServerTools contributors. Bundled libraries: see `THIRD_PARTY.md`.
