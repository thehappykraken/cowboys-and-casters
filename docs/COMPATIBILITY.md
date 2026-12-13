# Paper compatibility and implementation notes

## Vanilla clients

Players use an unmodified Minecraft 26.3 client. The server resource pack supplies all approved models, textures, armor geometry, GUIs, NPCs, wagon visuals, Sentinel visuals, and sounds.

## Redstone

This plugin does not patch or replace redstone behavior. Existing Paper configuration still controls redstone optimizations. Test timing-sensitive machines in staging with the same Paper build and configuration used in production.

## Carrier items and blocks

Paper plugins cannot create new registry items or blocks. FORAGER uses vanilla carriers plus persistent data and direct item-model components. The plugin distinguishes tagged FORAGER items from ordinary carrier items.

The plugin generates the shard ores in new chunks and the bundled Deepvault structures place Ancient Evertorches; the resource pack retextures these vanilla carriers:

| FORAGER block | Vanilla carrier |
|---|---|
| Flame ore | Orange glazed terracotta |
| Frost ore | Light blue glazed terracotta |
| Wind ore | Lime glazed terracotta |
| Light ore | Yellow glazed terracotta |
| Defense ore | Blue glazed terracotta |
| Blast ore | Red glazed terracotta |
| Strike ore | Purple glazed terracotta |
| Darkness ore | Black glazed terracotta |
| Ancient Evertorch | Pearlescent froglight |

Avoid using those carriers decoratively in FORAGER structure areas. The plugin treats broken carriers as their FORAGER equivalents while this alpha is active.

## Other plugins

Protection, inventory, custom-item, anti-cheat, vehicle, death-inventory, and resource-pack plugins may observe the same events. Validate them in staging. Soul Bound specifically needs testing against any plugin that changes death drops or keep-inventory behavior.

### GriefPrevention

GriefPrevention is an optional soft dependency (`compatibility.griefprevention`, default `true`; inert when GriefPrevention is not installed). When active:

- Freight wagon cargo ignores claims and follows wagon ownership: the owner and admins can always open it; others only when `wagons.public-storage` is `true`.
- Loading villagers into a wagon needs container trust where they stand; unloading them needs container trust where they would be dropped.
- Spell knockback (Repulse, Gust, Force Tap, Updraft, Ice/Wind Wall, Frost Nova, Shockwave) moves a mob only where the caster could attack it: the plugin fires a synthetic attack, so GriefPrevention applies its normal attack rules with the caster's claim trust (hostile mobs are always fair game; animals and villagers in a claim need container trust), and other protection plugins can deny it too. Spell damage is a normal player attack and follows the same rules. The Breach Sentinel and its conduits are never moved.
- Aimed spells hit players only where GriefPrevention would allow PvP: neither player is fresh-spawn immune and neither stands in a PvP safe-zone claim (unless an addon such as GPFlags cancels `PreventPvPEvent`). Without GriefPrevention, world PvP alone decides.
- Wagon placement asks every protection plugin through a synthetic `BlockPlaceEvent`, so GriefPrevention, WorldGuard and similar plugins can deny it.

## Performance

Wagons use one minecart carrier, one ItemDisplay model, and lightweight seat entities. The detailed appearance is a client-side model, not hundreds of server entities. The Sentinel, NPCs, and doors use the same display-model approach. Dynamic Evertorch lighting updates every five ticks and tracks only online holders.

Deepvault Surveys use the same synchronous structure search as vanilla `/locate`, so they are restricted: Overworld only, a 60-second per-player cooldown, a server-wide cooldown (`deepvault.survey-global-cooldown-seconds`, default 10), a search radius capped at 100 chunks, and `deepvault.survey-find-unexplored` off by default. Enabling unexplored searches can pause the server on public servers.

## Known limits

- Java worn appearance, custom trims, model layering, wagon slopes/slabs and Bedrock client rendering still need human client checks (see `CLIENT_ACCEPTANCE.md`). Automated server assertions do not prove visual quality or balanced Survival pacing.
- The Geyser companion covers Hood/Robe/Leggings only. It is not a complete port of station, wagon, NPC, boss, GUI or custom-trim visuals. See `../geyser/README.md` for the v2 mapping and `.mcpack` placement. Until a complete Bedrock GUI pack is tested, `ui.themed-menus: false` avoids Java custom-font decorations for mixed-client testing.
- Source targets Paper 26.3/Java 25. A different deployed server/API version needs a separate compatibility build.
- Historical project donations cannot be assigned to individuals when older files never recorded that detail. The refund workflow is deliberate and retains an administrator-visible audit boundary.
- There is no partial YAML-only checkpoint restore command. Use a stopped server/world snapshot for a coherent replay of inventories, entities, blocks and plugin receipts.
