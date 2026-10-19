Current release: [0.16.0-alpha.1](RELEASE_NOTES_0.16.0-alpha.1.md).

# 0.14.0-alpha.2 Paper audit release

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
