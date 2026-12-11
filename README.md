# FORAGER: The Lost Ages, Paper Edition

This repository is the Paper-authoritative port of Chapter I. It runs on a normal Paper 26.3 server with Java 25. Players join with an unmodified Minecraft 26.3 client and accept the required server resource pack. Fabric is not required on the server or client.

## Included distributions

`./gradlew build` produces two deployable files:

- `build/libs/forager-paper-<version>.jar`, the server plugin. It bundles the datapack (structures, loot, world generation, trims, and registry data), which Paper registers at startup as `ForagerLostAges/provided`.
- `build/distributions/forager-resource-pack-<version>.zip`, the required client visuals. Enable this ZIP locally for testing, or host it at a direct HTTPS URL for automatic delivery; Paper cannot serve it from the JAR.

`<version>` is `version` in `gradle.properties` for local builds, or the CI build id (see [docs/BUILD_AND_RELEASE.md](docs/BUILD_AND_RELEASE.md)).

The source repository also includes all artwork, structure files, validation tools, Gradle wrapper files, GitHub Actions, and operating documentation.

## Main systems

- Persistent Knowledge, Artisan Points, six Mastery tracks, functional skills, discoveries, rewards, and Mana, with in-game earning paths
- Chapter menu, skill menu, Arcane Workbench, Equipment Forge, Excavation Ledger, and Orin trading
- Eight magic affinities, 42 functional spells, biome-specific shard ores, wands, staffs, robes, hood, focus loading, spell selection, Mana, and magic enchantments
- Combo, Charging Leap, Soul Bound, eight magic equipment enchantments, equipment ranks, dyeable robes, armor trims, and shard trim bonuses
- Aurelian ruins and underground Deepvault jigsaw structures with converted Paper-safe structure files and loot
- Evertorch blocks, embers, charged handheld Evertorches, and temporary held light
- Player-driven four-stage community excavation campaign
- Nonmagical freight wagon with player-only driving position, seven rear seats, horse harness, 108 storage slots, native Paper input, and one-block step movement
- Six visual NPCs with server-side interaction paths
- Six-player Sigil Beacon finale, destructible conduits, Breach Sentinel boss, automatic rewards, and persistent Forge Doors
- Four Sentinel Shard relic recipes

## Quick start

1. Install Java 25 and use Paper 26.3.
2. Back up the entire server, especially the world and plugin data folders.
3. Run `./gradlew build`.
4. Copy the plugin JAR into the server's `plugins` directory. The datapack is bundled inside it; delete any old standalone `forager-datapack-*.zip` from the world's `datapacks` directory.
5. Host the resource-pack ZIP at a direct HTTPS URL, calculate its SHA-1, and enter both in `plugins/ForagerLostAges/config.yml` after the first server start.
6. Restart the server and confirm `/plugins`, that `ForagerLostAges/provided` appears in `/datapack list enabled`, and `/forager status`.
7. Complete the one-time admin setup in [docs/ADMIN_SETUP.md](docs/ADMIN_SETUP.md).
8. Run the staging checklist in [docs/PLAYTEST_CHECKLIST.md](docs/PLAYTEST_CHECKLIST.md) before production deployment.

For CI builds, artifact names, and publishing releases, see [docs/BUILD_AND_RELEASE.md](docs/BUILD_AND_RELEASE.md).

## Documentation

- [docs/PAPER_SERVER_INSTALL.md](docs/PAPER_SERVER_INSTALL.md)
- [docs/ADMIN_SETUP.md](docs/ADMIN_SETUP.md)
- [docs/PLAYTEST_CHECKLIST.md](docs/PLAYTEST_CHECKLIST.md)
- [docs/PLAYER_PROGRESSION.md](docs/PLAYER_PROGRESSION.md)
- [docs/COMPATIBILITY.md](docs/COMPATIBILITY.md)
- [docs/BUILD_AND_RELEASE.md](docs/BUILD_AND_RELEASE.md)
- [docs/MIGRATION_FROM_FABRIC.md](docs/MIGRATION_FROM_FABRIC.md)
- [docs/RELEASE_NOTES.md](docs/RELEASE_NOTES.md)

## Build

```powershell
.\gradlew.bat build
```

Linux:

```bash
./gradlew build
```

`build` runs the JUnit tests plus `validateForagerContent`, `validateStructures`, and `validateDistribution`. It requires Java 25 and Python 3 (Windows: `py -3`). The wrapper downloads Gradle 9.5.1 automatically. `-PofflinePaperApi=true` compiles against JARs in `../manual-deps` instead of Maven.

## Important carrier-block note

Paper cannot add true registry items or blocks. The plugin therefore tags vanilla carrier items with persistent data and assigns their `forager:*` item models. The required resource pack makes them look like the approved FORAGER assets. Eight glazed terracotta variants are reserved visually for shard ores, and pearlescent froglight is reserved for ancient Evertorches while the pack is active. See [docs/COMPATIBILITY.md](docs/COMPATIBILITY.md).

## License

Released under the [MIT License](LICENSE). The files under `src/main/resources/resource-pack/assets/minecraft/` override vanilla Minecraft assets and are not covered by this license; Minecraft is a trademark of Mojang AB and this project is not affiliated with Mojang or Microsoft.
