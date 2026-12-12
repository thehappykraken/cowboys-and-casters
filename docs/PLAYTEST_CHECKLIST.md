# Staging playtest checklist

## Startup

- Plugin enables without a stack trace.
- Datapack is enabled without registry or structure errors.
- Required resource pack downloads and displays models correctly.
- Existing Paper plugins and redstone machines still operate.

## Progression and interfaces

- One player reaching the marked mine opens it for everyone; no relic delivery is needed.
- Basic equipment upgrades, exploration, crafting and the four village service roles work without a fixed Orin, forge or casting sequence.
- Orin trades work and take the correct Relic Shard cost.
- The first verified generated FORAGER structure discovery awakens magic for everyone. Trade tiers follow completed excavation projects, and Sigil Beacons stay dormant until the four excavation projects are complete.
- Knowledge, Artisan Points, Mastery, skills, Mana, and discoveries survive a restart.
- Relics, shards, Deepvault exploration, frontier provisions, swimming, and Orin's forge lesson award their one-time progression rewards.
- Each of the six launch skills produces its described gameplay effect.
- Arcane Workbench, Forge, Ledger, and Chapter menus open and reject invalid input.

## Magic and equipment

- Every scroll can be learned only once.
- Affinity ranks consume 1, 2, 4, 8, then 16 shards.
- Wand and staff spell capacities and prerequisites are enforced.
- Crafted focuses begin with rank 1 in their crafting affinity, maxed affinities reject extra shards, and right-click unloads a spell.
- All 44 spells produce a gameplay effect. Resurrection prevents one lethal event within its armed radius.
- Physical, defensive, spell-power, mana-efficiency, radius, duration, and capacity ranks change their corresponding mechanics.
- Combo, Charging Leap, Soul Bound, and all magic equipment enchantments work from found enchantment books.
- Robes are fixed-colour (see `DYE_AND_CAMERA.md`) and accept vanilla plus Runebound/Stargazer trims.
- Shard trim materials grant their documented passive effects.

## World content

- Aurelian ruins and Deepvaults appear in newly generated chunks.
- All eight carrier ores generate in their documented biome groups in newly generated chunks.
- A Deepvault Survey locates a generated Deepvault, updates the compass target, and respects its cooldown.
- Deepvault rooms connect through traversable openings.
- Loot includes scrolls, fabrics, trim templates, enchantment books, and Sigils.
- Ancient Evertorches drop themselves with Silk Touch or may drop an Ember otherwise.
- Held Evertorches light the player and placed torches consume charges without dropping a torch.

## Wagon

- Craft, place, harness a horse, drive, and climb one-block terrain.
- Only players occupy the front driver position.
- Villagers load into rear seats.
- Players can board rear seats.
- Both 54-slot storage pages persist through restart.
- Empty storage slots and an inventory left open during a clean shutdown do not break wagon saving.
- Unloaded and reloaded chunks do not duplicate the wagon or visual.

## Finale

- Any eligible explorer can prepare Beacons once the four excavation projects are complete, including more than one per player. The sixth Beacon does not auto-start the encounter.
- The Breach Plinth lists missing requirements, then starts a ten-second countdown that cancels if readiness is lost. Readiness waits for the configured number of nearby living players (default six).
- Six conduits have independent health and block Sentinel damage.
- Sentinel abilities, health bar, visuals, and victory trigger work.
- Each eligible player receives the reward once.
- An eligible player who is offline at victory receives the reward on the next login, and a full inventory drops overflow safely.
- Forge Doors open and remain open after restart.
- All four Sentinel Shard relic recipes and abilities work.
