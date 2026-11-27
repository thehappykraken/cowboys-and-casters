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

## Performance

Wagons use one minecart carrier, one ItemDisplay model, and lightweight seat entities. The detailed appearance is a client-side model, not hundreds of server entities. The Sentinel, NPCs, and doors use the same display-model approach. Dynamic Evertorch lighting updates every five ticks and tracks only online holders.

Deepvault Surveys use the same synchronous structure search as vanilla `/locate`. A survey has a 60-second per-player cooldown. If the first survey causes a noticeable pause on your hardware, lower `deepvault.survey-radius-chunks` or set `deepvault.survey-find-unexplored` to `false`.
