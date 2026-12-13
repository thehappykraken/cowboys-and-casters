# Clothing assets

Created with the built-in image generation tool, followed by nearest-neighbor resizing to Minecraft UV dimensions and an exact transparent-face safety mask. No screenshots or mock character renders are represented as client validation.

## Source files

- `src/main/resources/resource-pack/assets/forager/textures/entity/equipment/humanoid/arcane_robes.png`
- Matching `humanoid_baby/arcane_robes.png`
- `humanoid_leggings/arcane_robes_leggings.png`
- `src/main/resources/resource-pack/assets/forager/textures/item/arcane_leggings.png`
- Equipment definition: `assets/forager/equipment/arcane_robes.json`
- Bedrock equivalents: `bedrock-clothing/textures/models/armor/forager_robes_1.png`, `forager_robes_2.png` and per-slot attachables.

## Prompt specifications

Robe: edit the original Minecraft humanoid armor UV atlas into a detailed purple/gold layered robe, pale inner shirt, brown leather belt and buckle, rune embroidery and cuffs. Keep the original flat 2:1 UV layout, transparent unused areas, and a fully open hood face. Preserve hood side/back fabric and crown seam. No perspective render, labels, backdrop or baked checker pattern.

Leggings: create a matching flat humanoid_leggings layer-2 UV atlas on the standard 64x32 layout, purple tailored legs, gold outer piping, knee embroidery and a matching waist. Leave the upper half and unused right-hand region transparent.

Icon: a centered pixel-art pair of purple arcane trousers with separate legs, brown belt, gold buckle/piping and violet knee runes on transparency. No character, label, shadow or border.

The finished Java atlas is 256x128. The complete face rectangle x32..63, y32..63 is alpha zero, verified by the build validator. The old opaque overlay is replaced with a transparent layer. The new cloth is fixed-color artwork so the existing leather dye cannot turn the details into a dark solid covering. Metadata dyes and user enchantments are preserved during the component migration. Client testing is still required for final UV alignment and armor trim appearance.

## NPC and cowboy hat generator

`tools/prepare_player_npcs.py` regenerates the six NPC item models, their texture atlases, the item definitions, the items-atlas entries and the cowboy hat. Its output is committed and it is not part of the Gradle build.

```sh
pip install -r tools/requirements-assets.txt
python3 tools/prepare_player_npcs.py [--preview out.png]
```

`--preview` writes a contact sheet of the generated characters for review.
