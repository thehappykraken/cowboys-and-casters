# FORAGER Paper 0.14.0-alpha.2 audit report

## Result

The repository passed the complete static release validator after the audit:

- 131 indexed custom item models
- 42 spells with scroll models and runtime effects
- 526 valid JSON files
- 18 readable structure files
- all resource-pack model, texture, loot-item, template-pool, configured-feature, and structure references resolved
- all 183 PNG files decoded successfully
- Gradle wrapper JAR and shell installer integrity checks passed

The project is ready for the GitHub Actions build and a staging-server playtest. A live Paper server test remains mandatory before production because plugin interoperability, entity behavior, registry loading, and world generation cannot be proven by static validation alone.

## Critical fixes completed

- Removed unsafe asynchronous player-profile serialization.
- Fixed wagon inventory serialization with empty slots and flushed open storage during shutdown saves.
- Added actual biome-specific shard ore generation in new Paper chunks.
- Corrected invalid placed-feature references in the datapack.
- Made crafted wands and staffs inherit rank 1 in their crafting affinity.
- Prevented Arcane Workbench shard loss at maximum affinity.
- Added right-click spell unloading and enough GUI space for every spell in each focus tree.
- Corrected spell descriptions and several mismatched runtime effects.
- Made Bound Dead avoid players and acquire hostile targets.
- Made all six launch civilization skills functional.
- Added one-time in-game sources for Knowledge, Mastery, and Artisan Points.
- Made physical, defensive, and magic Equipment Forge ranks affect gameplay.
- Enforced the intended Chapter I milestone gates.
- Added a functioning Deepvault Survey locator.
- Made offline and full-inventory finale rewards recover safely.
- Added stale-finale cleanup after interrupted server sessions.
- Corrected Sentinel ability timing and shielded it from all damage while conduits survive.
- Removed the closed Forge Door visual when the permanent door opens.
- Reduced dynamic-light disk traffic and stopped temporary lighting from deleting existing light blocks.
- Protected thrown Obsidian Messengers during logout and clean shutdown.
- Added clean-shutdown recovery for pending Soul Bound items.

## Required staging checks

1. Let GitHub Actions run `validateForagerContent` and `clean build` on Java 25.
2. Install the resulting plugin, datapack, and hosted resource pack on a non-production Paper 26.2 copy.
3. Generate fresh chunks and verify each shard ore, Aurelian ruins, and Deepvault generation.
4. Complete the full path with at least six test players, including all four Ledger stages and the finale.
5. Restart once with a loaded wagon, once during an incomplete finale, and once after Forge Door victory.
6. Test Soul Bound and temporary lighting alongside the server's existing inventory, protection, anti-cheat, and resource-pack plugins.
7. Load-test multiple wagons, several spellcasters, and the Sentinel encounter while monitoring MSPT and memory.

See `docs/PLAYTEST_CHECKLIST.md` for the step-by-step acceptance checklist.
