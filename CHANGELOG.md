# Changelog

Every change to Neo-Ledger, newest first. Versions follow the Ledger release the port is based on.

## 1.3.5 (2026-12-02)

First release: Ledger 1.3.5 ported from Fabric 1.21 to NeoForge 1.21.1.

### Changed (compared with Ledger 1.3.5 on Fabric)
- Runs on NeoForge 21.1 with Kotlin for Forge instead of Fabric API and Fabric Language Kotlin.
- Permission nodes are checked through NeoForge's permission API (LuckPerms supports it). Without a permission mod they fall back to the same operator levels as before.
- Messages are translated into each player's language on the server, replacing server-translations-api. Players without the mod see the text instead of translation keys.
- Networking channels are optional, so players without a Ledger client mod, and vanilla clients, can join.
- SQLite is shipped as a jar-in-jar library, so NeoForge can use a single copy when another mod brings it too.
- Ledger does nothing outside dedicated servers, as on Fabric.
