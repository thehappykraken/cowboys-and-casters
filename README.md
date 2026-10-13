# FORAGER: The Lost Ages, Paper Edition

This repository is the Paper-authoritative port of Chapter I. It runs on a normal Paper 26.2 server with Java 25. Players join with an unmodified Minecraft 26.2 client and accept the required server resource pack. Fabric is not required on the server or client.

## Included distributions

`./gradlew build` produces three deployable files:

- `build/libs/forager-paper-0.16.0-alpha.1.jar`, the server plugin
- `build/distributions/forager-resource-pack-0.16.0-alpha.1.zip`, the required client visuals
- `build/distributions/forager-datapack-0.16.0-alpha.1.zip`, structures, loot, world generation, trims, and registry data

The source repository also includes all artwork, structure files, validation tools, Gradle wrapper files, GitHub Actions, and operating documentation.

This is the corrected 0.16.0-alpha.1 release. See [release notes](docs/RELEASE_NOTES_0.16.0-alpha.1.md) and [deferred server/client checks](docs/DEFERRED_VALIDATION.md).

## Main systems

- Persistent Knowledge, Artisan Points, six Mastery tracks, 36 runtime skills, discoveries, rewards, and Mana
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
- Weekly contribution competitions, persistent delivery mailbox, interactive discovery/expedition pages and themed inventory menus

Read [START_HERE.md](START_HERE.md), then [docs/PAPER_SERVER_INSTALL.md](docs/PAPER_SERVER_INSTALL.md).
Read [docs/CHAPTER_I_IMPLEMENTATION_STATUS.md](docs/CHAPTER_I_IMPLEMENTATION_STATUS.md) for the current implementation status, player path, and gaps that remain before launch.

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

## Full verification

With Java 25 and normal internet access, run the complete build plus disposable Paper-server smoke test:

```powershell
py -3 tools/full_test.py
```

Linux or macOS:

```bash
python3 tools/full_test.py
```

The same full test runs in GitHub Actions. Details and offline options are in [docs/FULL_TESTING.md](docs/FULL_TESTING.md).

## Important carrier-block note

Paper cannot add true registry items or blocks. The plugin tags vanilla carrier items with persistent data and assigns their `forager:*` item models. The resource pack changes the appearance of eight vanilla glazed terracotta colors globally. Generated ore positions are tracked so ordinary player-placed blocks do not yield shards. See [docs/COMPATIBILITY.md](docs/COMPATIBILITY.md).
