# Unreleased — security hardening and repository cleanup

## Security hardening

- `/forager doctor` is admin-only (`forager.admin`).
- Wagons: placement respects protection plugins and `wagons.max-per-player` (default 10; admins exempt). Only the owner (or an admin) can drive, harness a tamed horse of theirs, load villagers, or release the horse; rear seats stay open. Cargo access follows GriefPrevention chest rules when active, else `wagons.public-storage`. New `/forager wagon remove` dismantles an owned wagon and drops its cargo and item. The harnessed horse is no longer teleported into blocks.
- Deepvault Survey: Overworld only, server-wide cooldown (`deepvault.survey-global-cooldown-seconds`), radius capped at 100 chunks. Defaults changed to `survey-radius-chunks: 100` and `survey-find-unexplored: false`; existing configs keep their values (the radius is capped regardless).
- Evertorch torches are tracked in chunk data instead of `placed-objects.yml`. Legacy `evertorch_flame` entries are dropped on startup and those torches become ordinary torches. Per-chunk lookup now uses an index instead of scanning every placed object.
- Evertorch dynamic lights are recovered from chunk data after a crash; the `dynamic-lights.yml` recovery file is no longer written (a legacy file is consumed once and deleted).
- Item-stored enchantment levels (max 3), equipment ranks (damage 3, others 5), focus affinities (max 8), loaded spells and Evertorch charges (max 64) are clamped on read; forged items cannot exceed them.
- Resurrection no longer intercepts `/kill`. Soulbound handles deaths at `MONITOR`, after other plugins decide keepInventory.
- Obsidian Messenger respects denied item use and uses visual lightning plus 5 direct damage instead of real lightning.
- Summon Undead: blocked where PvP is disabled (GriefPrevention), spawned through the spawn event, only targets hostile monsters, and drops no items or XP. Wall spells no longer delete arrows or tridents; they stop them. Spell knockback respects claims.
- Aurelian discovery and collection saves only write the profile when something new was discovered.
- New optional soft dependency on GriefPrevention (`compatibility.griefprevention`, default `true`).

## Packaging

- The datapack is now bundled in the plugin JAR and registered through Paper's datapack discovery (`PluginBootstrap`, `paper-plugin.yml`). The standalone `forager-datapack-*.zip` is no longer built or installed; delete any copy left in `WORLD/datapacks/`.
- The plugin descriptor moved from `plugin.yml` to `paper-plugin.yml`, which Paper requires for a bootstrapper. `/forager` (alias `/fla`) is now registered through Paper's command lifecycle event instead of `plugin.yml`.
- The resource pack is still a separate ZIP at a direct HTTPS URL; Paper only sends clients a URL and SHA-1.

## 26.3 data and resource pack migration

- Targets Paper 26.3 (data pack format 121.0, resource pack format 97.1). `paperVersion` is `26.3.build.253-stable` and `api-version` is `26.3`.
- `trim_material`: `asset_name` replaced by `palette_id` (`forager:trim/<material>`).
- `worldgen/configured_feature` renamed to `worldgen/feature`; the ore `config` wrapper is flattened.
- Block states use `"minecraft:id"` strings or `{id, properties}` instead of `{Name, Properties}`.
- Structure `spawn_overrides` use `count` instead of `minCount`/`maxCount`.
- Loot table `functions` became `modifier`, and each `function` key became `type`.
- The root advancement `chapter1/awaken_the_forge` now declares a `background`, which 26.3 requires for visible roots.
- Resource pack: `assets/minecraft/atlases/armor_trims.json` is gone. Material palettes moved from `textures/trims/color_palettes/` to `textures/palettes/trim/`, and the trim item atlas uses `palette_key: minecraft:trim_base`.
- Runebound and Stargazer trims declare `forager:trim_base` as their base palette in `*.png.mcmeta`. It is an 8-color palette with white at index 2, so they take color 3 of every material palette, which is the old flat color for the Forager materials. The old `*_flat` palettes and `white_key.png` are removed. Vanilla materials now show their own palette color 3 on these two patterns instead of the former custom flat colors.

## Runtime

- Finale health is clamped to the server attribute cap.
- Failed finale starts clean up spawned actors and keep deposited Sigils.
- Station migration backs up carrier data and preserves unrelated blocks and occupied lecterns.
- Survival station pickup is sneak + left-click.
- Five runtime classes (DeploymentDiagnostics, MenuService, FinaleService, WagonService, PlacedVisualService) were reconstructed from the stationfix JAR.

# 0.14.0-alpha.2 — Paper audit release

- Rebuilt Chapter I as a Paper 26.2 plugin using Java 25.
- Converted approved assets to a required vanilla-client resource pack.
- Converted Aurelian ruins and Deepvaults to a Paper-safe datapack.
- Reimplemented persistence, progression, skills, magic, equipment, trims, Evertorch, community campaign, NPCs, wagon, finale, rewards, and Forge Doors through the Paper API.
- Added automatic campaign milestones and minimal one-time admin setup.
- Added GitHub Actions, server install scripts, release validation, compatibility documentation, and a full staging checklist.

This is an alpha intended for a complete staging playtest before use on the live server.

## Complete-system audit changes

- Fixed wagon storage serialization and open-inventory shutdown saves.
- Added real biome-specific shard ore generation for new Paper chunks and corrected configured-feature references.
- Added enforced campaign gates for Orin, the Forge, magic, the Ledger, and the finale.
- Added natural Knowledge, Artisan Point, and Mastery discovery rewards.
- Made all six launch skills functional and preserved Resonant Mind's Mana bonus.
- Added effective physical, defensive, and five magic equipment-rank paths.
- Added initial shard affinity to crafted wands and staffs, spell unloading, and maximum-rank protection.
- Corrected spell behavior and descriptions, plus Bound Dead targeting.
- Made finale rewards safe for offline players and full inventories.
- Added stale-finale recovery, persistent Forge Door opening, and properly timed Sentinel abilities.
- Prevented avoidable Obsidian Messenger loss on logout or clean shutdown.
- Reduced dynamic-light disk writes and protected pre-existing light blocks.
- Expanded release validation to cover runtime spell effects, loot item models, worldgen references, and critical regressions.
