# Dye and camera implementation boundaries

## Dye support

Source inspection: `assets/forager/equipment/arcane_robes.json` uses fixed-color equipment layers. `ForagerItems` already uses leather carriers, assigns an initial purple leather color and preserves colors during targeted item migration. No dyeable equipment layer is currently defined. Item illustrations are also fixed artwork.

A later dye pass should:

1. Preserve the existing purple/gold textures as the baseline and back up their hashes.
2. Produce neutral cloth shading and transparency masks for hood, robe and leggings. Keep gold, buttons, trim details and the hood's transparent face on fixed overlays.
3. Add `dyeable` to the cloth equipment layers for humanoid, humanoid_baby and humanoid_leggings. Preserve overlay ordering and use the existing purple as the undyed default.
4. Add a compatible item-model dye tint and tint-indexed neutral inventory art, while retaining fixed decorative overlays.
5. Test red, blue, white, black and mixed dyes, cauldron washing, armor trims and inventory/worn consistency on the target Java client. Verify item ID, names, upgrades, damage, PDC and saved dye values survive crafting and migration.
6. Treat Bedrock/Geyser colors as separate client acceptance work.

Mojang's custom equipment layer documentation explains `dyeable` and `color_when_undyed`:
https://www.minecraft.net/en-us/article/minecraft-java-edition-1-21-2
The directory layout has evolved since that article; use the current target version's equipment directory, already present in this source.

## Camera

A normal Paper plugin cannot set the Java client's selected first/rear/front perspective through the public player API. The available spectator-target API is restricted to spectator mode and does not implement the requested survival-driving behavior. Alpha 10 shows the normal Toggle Perspective key hint on boarding.

A future optional client bridge could send a versioned plugin message on board/dismount. A cooperating client mod would select rear third person, save the prior setting and restore it when leaving the wagon or disconnecting. This needs an explicit client feature; a resource pack cannot implement it.

Paper Player API:
https://jd.papermc.io/paper/26.3/org/bukkit/entity/Player.html
