# Neo-Ledger

![Neo-Ledger](media/neo-ledger-icon.png)

Neo-Ledger is a NeoForge 1.21.1 port of [Ledger](https://github.com/QuiltServerTools/Ledger) 1.3.5 by QuiltServerTools: a server-side tool that logs world changes (blocks, items, entities, containers) and can search, preview, roll back and restore them.

This is an unofficial port. Please report problems with it here, not to the Ledger team.

## Install
Put the Neo-Ledger jar in the server's `mods` folder together with [Kotlin for Forge](https://modrinth.com/mod/kotlin-for-forge) 5.10.0 or newer. Ledger is server-side only: players don't need it, and vanilla clients can join. It does nothing in single player.

On first start Ledger writes `config/ledger.toml`. By default the database is `ledger.sqlite` in the world folder.

## Using it
Commands, parameters and settings are the same as Ledger's, so Ledger's [documentation](https://quiltservertools.github.io/Ledger/latest/) applies: `/ledger` (or `/lg`) `inspect`, `search`, `page`, `rollback`, `restore`, `preview`, `purge`, `status`, `tp`, `player`.

### Permissions
Ledger checks permission nodes through NeoForge's permission API, so LuckPerms and other permission mods can grant them. Without one, each node falls back to an operator level (3, or `purgePermissionLevel` for purge).

| Node | Allows |
|---|---|
| `ledger.commands.root` | `/ledger`, `/lg` and `page` |
| `ledger.commands.inspect` | `inspect` |
| `ledger.commands.search` | `search` |
| `ledger.commands.rollback` | `rollback`, `restore` |
| `ledger.commands.preview` | `preview` |
| `ledger.commands.purge` | `purge` |
| `ledger.commands.status` | `status` |
| `ledger.commands.tp` | `tp` |
| `ledger.commands.player` | `player` |
| `ledger.networking` | talking to a Ledger client mod |

### Differences from Ledger on Fabric
- Messages are translated on the server into each player's language (Fabric used server-translations-api). The language files are in `assets/ledger/lang/`.
- Permissions go through NeoForge's permission API instead of fabric-permissions-api.
- Ledger's networking channels are registered as optional, so they don't stop anyone joining. No NeoForge Ledger client mod exists yet.
- Databases made by Ledger 1.3.5 on Fabric can be used as they are.

## Build
`gradlew build` with JDK 21. The jar is `build/libs/ledger-<version>+neoforge-1.21.1.jar` (the `-slim` jar beside it leaves out the bundled Exposed and konf classes).

## Layout
The code keeps Ledger's packages, so upstream fixes are easy to carry over. NeoForge-specific code is in `platform/` and `mixin/platform/`.

| Package | What it does |
|---|---|
| `actions/`, `actionutils/` | The logged action types, how they are rolled back and restored, search parameters, previews. |
| `callbacks/` | Ledger's events, fired by the mixins. `Event` stands in for Fabric API's event class. |
| `commands/` | `/ledger` and its subcommands and parameters. |
| `config/` | `ledger.toml` (konf). |
| `database/` | The SQLite database (Exposed), the action queue and caches. |
| `listeners/` | Turns Ledger's events and NeoForge's player/world events into logged actions. |
| `mixin/` | Hooks into Minecraft that fire Ledger's events. |
| `mixin/platform/` | NeoForge-only hooks: blocks broken by players (`ServerPlayerGameModeMixin`), translating messages (`ServerPlayerMixin`). |
| `network/` | Packets for Ledger client mods. |
| `platform/` | NeoForge glue: `Permissions`, `ServerTranslations`, `PlayerBlockBreakCallback`, `LedgerMixinPlugin` (mixins only on dedicated servers). |
| `api/` | The API other mods use: `Ledger.api`, extensions. |

## Changes
See `CHANGELOG.md`.

## License
LGPL-3.0, like Ledger: see `LICENSE.md` and `LICENSE-GPL.txt` (the GPL text the LGPL builds on). Ledger is by Potatoboy9999 and the QuiltServerTools contributors. Bundled libraries: see `THIRD_PARTY.md`.
