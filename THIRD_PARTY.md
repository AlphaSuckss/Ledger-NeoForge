# Third-party code

Neo-Ledger is a port of [Ledger](https://github.com/QuiltServerTools/Ledger) by Potatoboy9999 and the QuiltServerTools contributors, licensed under the LGPL-3.0 (`LICENSE.md`, with the GPL-3.0 text in `LICENSE-GPL.txt`). The port is under the same license.

The jar bundles these libraries, as Ledger's Fabric jar does:

| Library | Version | License | Packed as |
|---|---|---|---|
| [Exposed](https://github.com/JetBrains/Exposed) (core, dao, jdbc, java-time) | 0.46.0 | Apache-2.0 | classes in the jar |
| [SQLite JDBC](https://github.com/xerial/sqlite-jdbc) | 3.44.1.0 | Apache-2.0 | jar-in-jar |
| [H2](https://github.com/h2database/h2database) | 2.3.232 | MPL-2.0 / EPL-1.0 | jar-in-jar |
| [MySQL Connector/J](https://github.com/mysql/mysql-connector-j) | 9.6.0 | GPL-2.0 with the Universal FOSS Exception | jar-in-jar |
| [MariaDB Connector/J](https://github.com/mariadb-corporation/mariadb-connector-j) | 3.5.7 | LGPL-2.1 | jar-in-jar |
| [PostgreSQL JDBC](https://github.com/pgjdbc/pgjdbc) | 42.7.9 | BSD-2-Clause | jar-in-jar |
| [Kotlin](https://github.com/JetBrains/kotlin) (stdlib, reflect) | 2.2.20 | Apache-2.0 | jar-in-jar |
| [kotlinx.coroutines](https://github.com/Kotlin/kotlinx.coroutines) (core) | 1.10.2 | Apache-2.0 | jar-in-jar |
| [HikariCP](https://github.com/brettwooldridge/HikariCP) | 7.0.2 | Apache-2.0 | relocated |
| [konf](https://github.com/uchuhimo/konf) (core, toml) | 1.1.2 | Apache-2.0 | classes in the jar |
| [Jackson](https://github.com/FasterXML/jackson) (core, databind, annotations, jsr310, kotlin) | 2.12.2 | Apache-2.0 | relocated to `com.github.quiltservertools.libs` |
| [toml4j](https://github.com/mwanji/toml4j) | 0.7.2 | MIT | relocated |
| [Reflections](https://github.com/ronmamo/reflections) | 0.9.12 | WTFPL / BSD-2-Clause | relocated |
| [Javassist](https://github.com/jboss-javassist/javassist) | 3.26.0-GA | MPL-1.1 / LGPL-2.1 / Apache-2.0 | relocated |
| [Apache Commons Text](https://commons.apache.org/proper/commons-text/) | 1.9 | Apache-2.0 | relocated |
| [Apache Commons Lang](https://commons.apache.org/proper/commons-lang/) | 3.11 | Apache-2.0 | relocated |

The jar-in-jar libraries are the unmodified jars from Maven Central. Their license texts are in each project's repository, linked above.

The H2, MySQL, MariaDB and PostgreSQL support follows [Ledger Databases](https://github.com/QuiltServerTools/ledger-databases) by the QuiltServerTools contributors (LGPL-3.0): its config section and the connection settings for each database are reused in `database/DatabaseType.kt`.

SLF4J and Gson are not bundled: Minecraft provides them.
