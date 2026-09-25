# FORAGER: The Lost Ages, Paper Edition

This repository is the Paper-authoritative port of Chapter I. It runs on a normal Paper 26.2 server with Java 25. Players join with an unmodified Minecraft 26.2 client and accept the required server resource pack. Fabric is not required on the server or client.

## Included distributions

`./gradlew build` produces three deployable files:

- `build/libs/forager-paper-0.14.0-alpha.1.jar`, the server plugin
- `build/distributions/forager-resource-pack-0.14.0-alpha.1.zip`, the required client visuals
- `build/distributions/forager-datapack-0.14.0-alpha.1.zip`, structures, loot, world generation, trims, and registry data

The source repository also includes all artwork, structure files, validation tools, Gradle wrapper files, GitHub Actions, and operating documentation.

## Main systems

- Persistent Knowledge, Artisan Points, six Mastery tracks, skills, discoveries, rewards, and Mana
- Chapter menu, skill menu, Arcane Workbench, Equipment Forge, Excavation Ledger, and Orin trading
- Eight magic affinities, 42 spells, wands, staffs, robes, hood, shard ores, focus loading, spell selection, Mana, and magic enchantments
- Combo, Charging Leap, Soul Bound, nine magic equipment enchantments, equipment ranks, dyeable robes, armor trims, and shard trim bonuses
- Aurelian ruins and underground Deepvault jigsaw structures with converted Paper-safe structure files and loot
- Evertorch blocks, embers, charged handheld Evertorches, and temporary held light
- Player-driven four-stage community excavation campaign
- Nonmagical freight wagon with player-only driving position, seven rear seats, horse harness, 108 storage slots, native Paper input, and one-block step movement
- Six visual NPCs with server-side interaction paths
- Six-player Sigil Beacon finale, destructible conduits, Breach Sentinel boss, automatic rewards, and persistent Forge Doors
- Four Sentinel Shard relic recipes

Read [START_HERE.md](START_HERE.md), then [docs/PAPER_SERVER_INSTALL.md](docs/PAPER_SERVER_INSTALL.md).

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

The build requires Java 25. The wrapper downloads Gradle 9.5.1 automatically.

## Important carrier-block note

Paper cannot add true registry items or blocks. The plugin therefore tags vanilla carrier items with persistent data and assigns their `forager:*` item models. The required resource pack makes them look like the approved FORAGER assets. Eight glazed terracotta variants are reserved visually for shard ores, and pearlescent froglight is reserved for ancient Evertorches while the pack is active. See [docs/COMPATIBILITY.md](docs/COMPATIBILITY.md).
