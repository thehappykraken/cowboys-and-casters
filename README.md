# FORAGER: The Lost Ages, Paper Edition

This repository is the Paper-authoritative port of Chapter I. It runs on a normal Paper 26.3 server with Java 25. Players join with an unmodified Minecraft 26.3 client and accept the required server resource pack. Fabric is not required on the server or client.

## Included distributions

`./gradlew build` produces two deployable files:

- `build/libs/forager-paper-0.16.0-alpha.6.jar`, the server plugin. It bundles the datapack (structures, loot, world generation, trims, and registry data), which Paper registers at startup as `ForagerLostAges/provided`.
- `build/distributions/forager-resource-pack-0.16.0-alpha.6.zip`, the required client visuals. Enable this ZIP locally for testing, or host it at a direct HTTPS URL for automatic delivery; Paper cannot serve it from the JAR.

The source repository also includes all artwork, structure files, validation tools, Gradle wrapper files, GitHub Actions, and operating documentation.

## Main systems

- Persistent Knowledge, Artisan Points, six Mastery tracks, functional skills, discoveries, rewards, and Mana, with in-game earning paths
- Chapter menu, skill menu, Arcane Workbench, Equipment Forge, Excavation Ledger, and Orin trading
- Eight magic affinities, 42 functional spells, biome-specific shard ores, wands, staffs, robes, hood, focus loading, spell selection, Mana, and magic enchantments
- Combo, Charging Leap, Soul Bound, nine magic equipment enchantments, equipment ranks, dyeable robes, armor trims, and shard trim bonuses
- Aurelian ruins and underground Deepvault jigsaw structures with converted Paper-safe structure files and loot
- Evertorch blocks, embers, charged handheld Evertorches, and temporary held light
- Player-driven four-stage community excavation campaign
- Nonmagical freight wagon with player-only driving position, seven rear seats, horse harness, 108 storage slots, native Paper input, and one-block step movement
- Six visual NPCs with server-side interaction paths
- Six-player Sigil Beacon finale, destructible conduits, Breach Sentinel boss, automatic rewards, and persistent Forge Doors
- Four Sentinel Shard relic recipes

Read [START_HERE.md](START_HERE.md), then [docs/PAPER_SERVER_INSTALL.md](docs/PAPER_SERVER_INSTALL.md).
The 26.3 integration changes and test scope are recorded in [docs/INTEGRATION_0.16.0-alpha.6.md](docs/INTEGRATION_0.16.0-alpha.6.md).

## Build

```powershell
.\gradlew.bat validateForagerContent
.\gradlew.bat build
```

Linux:

```bash
./gradlew validateForagerContent
./gradlew build
```

The build requires Java 25 and Python 3 (Windows: `py -3`). CI retains the owner's commit/tag build IDs through `-PbuildId`; local builds use the release version. The wrapper downloads Gradle 9.5.1 automatically.

## Important carrier-block note

Paper cannot add true registry items or blocks. The plugin therefore tags vanilla carrier items with persistent data and assigns their `forager:*` item models. The required resource pack makes them look like the approved FORAGER assets. Eight glazed terracotta variants are reserved visually for shard ores, and pearlescent froglight is reserved for ancient Evertorches while the pack is active. See [docs/COMPATIBILITY.md](docs/COMPATIBILITY.md).
