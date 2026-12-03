# Third-party code

Neo-Ledger is a port of [Ledger](https://github.com/QuiltServerTools/Ledger) by Potatoboy9999 and the QuiltServerTools contributors, licensed under the LGPL-3.0 (`LICENSE.md`, with the GPL-3.0 text in `LICENSE-GPL.txt`). The port is under the same license.

The jar bundles these libraries, as Ledger's Fabric jar does:

| Library | Version | License | Packed as |
|---|---|---|---|
| [Exposed](https://github.com/JetBrains/Exposed) (core, dao, jdbc, java-time) | 0.46.0 | Apache-2.0 | classes in the jar |
| [SQLite JDBC](https://github.com/xerial/sqlite-jdbc) | 3.44.1.0 | Apache-2.0 | jar-in-jar |
| [konf](https://github.com/uchuhimo/konf) (core, toml) | 1.1.2 | Apache-2.0 | classes in the jar |
| [Jackson](https://github.com/FasterXML/jackson) (core, databind, annotations, jsr310, kotlin) | 2.12.2 | Apache-2.0 | relocated to `com.github.quiltservertools.libs` |
| [toml4j](https://github.com/mwanji/toml4j) | 0.7.2 | MIT | relocated |
| [Reflections](https://github.com/ronmamo/reflections) | 0.9.12 | WTFPL / BSD-2-Clause | relocated |
| [Javassist](https://github.com/jboss-javassist/javassist) | 3.26.0-GA | MPL-1.1 / LGPL-2.1 / Apache-2.0 | relocated |
| [Apache Commons Text](https://commons.apache.org/proper/commons-text/) | 1.9 | Apache-2.0 | relocated |
| [Apache Commons Lang](https://commons.apache.org/proper/commons-lang/) | 3.11 | Apache-2.0 | relocated |

Kotlin, kotlinx.coroutines, SLF4J and Gson are not bundled: Kotlin for Forge and Minecraft provide them.
