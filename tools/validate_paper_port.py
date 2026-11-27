#!/usr/bin/env python3
"""Static release validation for the Paper port and its client resource pack."""
from __future__ import annotations

import gzip
import json
import re
import struct
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
RES = ROOT / "src/main/resources/resource-pack"
DATA = ROOT / "src/main/resources/datapack"
JAVA = ROOT / "src/main/java"
errors: list[str] = []


def fail(message: str) -> None:
    errors.append(message)


def read_json(path: Path):
    try:
        return json.loads(path.read_text(encoding="utf-8"))
    except Exception as exception:
        fail(f"Invalid JSON {path.relative_to(ROOT)}: {exception}")
        return {}


json_files = list(RES.rglob("*.json")) + list(DATA.rglob("*.json"))
for file in json_files:
    read_json(file)

resource_meta = read_json(RES / "pack.mcmeta")
data_meta = read_json(DATA / "pack.mcmeta")
# Modern pack metadata uses [major, minor] bounds. Do not restore the legacy
# decimal pack_format check: 107.1 is not the format of the deployed 26.3 server.
def validate_pack(meta, expected, label):
    pack = meta.get("pack", {})
    if pack.get("min_format") != expected or pack.get("max_format") != expected:
        fail(f"{label} must target Minecraft 26.3 using min_format=max_format={expected}")
    if "pack_format" in pack:
        fail(f"{label} must use modern min_format/max_format metadata")
validate_pack(resource_meta, [97, 1], "Resource pack")
validate_pack(data_meta, [121, 0], "Data pack")


def palette_file(identifier: str) -> Path:
    namespace, _, path = identifier.rpartition(":")
    return RES / "assets" / (namespace or "minecraft") / "textures/palettes" / f"{path}.png"


def check_palette(identifier, owner: str, expected_pixels: int = 8) -> None:
    # Vanilla palettes ship with the client; only forager: palettes live in this pack.
    if not isinstance(identifier, str) or not identifier.startswith("forager:"):
        return
    file = palette_file(identifier)
    if not file.is_file():
        fail(f"{owner} references missing palette {identifier} ({file.relative_to(ROOT)})")
        return
    header = file.read_bytes()[:24]
    width, height = struct.unpack(">II", header[16:24])
    # The client maps palettes pixel for pixel and rejects a base/target size mismatch.
    if width * height != expected_pixels:
        fail(f"Palette {identifier} has {width * height} colors; trim palettes need {expected_pixels}")


for material in (DATA / "data/forager/trim_material").glob("*.json"):
    check_palette(read_json(material).get("palette_id"), str(material.relative_to(ROOT)))
for meta in (RES / "assets/forager/textures/trims").rglob("*.png.mcmeta"):
    check_palette(read_json(meta).get("palette", {}).get("base_palette"), str(meta.relative_to(ROOT)))
for atlas in (RES / "assets/minecraft/atlases").glob("*.json"):
    for source in read_json(atlas).get("sources", []):
        if source.get("type") == "minecraft:paletted_permutations":
            check_palette(source.get("palette_key"), str(atlas.relative_to(ROOT)))
            for palette in source.get("permutations", {}).values():
                check_palette(palette, str(atlas.relative_to(ROOT)))

index = [line.strip() for line in (ROOT / "src/main/resources/paper-item-index.txt").read_text().splitlines() if line.strip() and not line.startswith("#")]
index_set = set(index)
for item_id in index:
    if not (RES / "assets/forager/items" / f"{item_id}.json").is_file():
        fail(f"Indexed item model is missing: forager:{item_id}")


def walk(value):
    if isinstance(value, dict):
        for key, child in value.items():
            yield key, child
            yield from walk(child)
    elif isinstance(value, list):
        for child in value:
            yield from walk(child)


for item_file in (RES / "assets/forager/items").glob("*.json"):
    data = read_json(item_file)
    for key, value in walk(data):
        if key != "model" or not isinstance(value, str) or not value.startswith("forager:"):
            continue
        model = value.split(":", 1)[1]
        if not (RES / "assets/forager/models" / f"{model}.json").is_file():
            fail(f"{item_file.name} references missing model {value}")

# Custom items created by loot tables must exist in the Paper item index.
for data_file in DATA.rglob("*.json"):
    data = read_json(data_file)
    for key, value in walk(data):
        if key == "minecraft:item_model" and isinstance(value, str) and value.startswith("forager:"):
            item_id = value.split(":", 1)[1]
            if item_id not in index_set:
                fail(f"{data_file.relative_to(ROOT)} creates an unindexed item model {value}")

for model_file in (RES / "assets/forager/models").rglob("*.json"):
    data = read_json(model_file)
    parent = data.get("parent", "")
    if isinstance(parent, str) and parent.startswith("forager:"):
        model = parent.split(":", 1)[1]
        if not (RES / "assets/forager/models" / f"{model}.json").is_file():
            fail(f"{model_file.relative_to(ROOT)} references missing parent {parent}")
    for texture in data.get("textures", {}).values():
        if not isinstance(texture, str) or texture.startswith("#") or texture.startswith("minecraft:"):
            continue
        namespace, name = texture.split(":", 1) if ":" in texture else ("forager", texture)
        path = RES / f"assets/{namespace}/textures/{name}.png"
        if not path.is_file():
            fail(f"{model_file.relative_to(ROOT)} references missing texture {texture}")

for file in JAVA.rglob("*.java"):
    text = file.read_text(encoding="utf-8")
    if "net.fabricmc" in text or "net.minecraft." in text:
        fail(f"Fabric/Minecraft implementation import remains in {file.relative_to(ROOT)}")

for file in (DATA / "data/forager/structure").rglob("*.nbt"):
    try:
        raw = gzip.decompress(file.read_bytes())
    except Exception as exception:
        fail(f"Unreadable structure {file.relative_to(ROOT)}: {exception}")
        continue
    for forbidden in (b"forager:ancient_evertorch", b"forager:flame_shard_ore", b"forager:frost_shard_ore", b"forager:wind_shard_ore", b"forager:light_shard_ore", b"forager:defense_shard_ore", b"forager:blast_shard_ore", b"forager:strike_shard_ore", b"forager:darkness_shard_ore"):
        if forbidden in raw:
            fail(f"Unconverted custom block {forbidden.decode()} in {file.relative_to(ROOT)}")

for file in list((DATA / "data/forager/tags/item").rglob("*.json")) + list((DATA / "data/minecraft/tags/item").rglob("*.json")):
    if re.search(r'"forager:[^"]+"', file.read_text(encoding="utf-8")):
        fail(f"Paper data pack item tag still references a non-registry custom item: {file.relative_to(ROOT)}")

# Paper cannot register custom block IDs through an ordinary data pack.
for tag in (DATA / "data").glob("*/tags/block/**/*.json"):
    for value in read_json(tag).get("values", []):
        identifier = value.get("id", "") if isinstance(value, dict) else value
        if isinstance(identifier, str) and identifier.startswith("forager:"):
            fail(f"Non-registry block in tag {tag.relative_to(ROOT)}: {identifier}")

# 26.3 registry schema migrations must be present, not just the pack version.
for material in (DATA / "data/forager/trim_material").glob("*.json"):
    value = read_json(material)
    if value.get("palette_id") != "forager:trim/" + material.stem or "asset_name" in value:
        fail(f"Trim material lacks its 26.3 palette: {material.name}")
for structure in (DATA / "data/forager/worldgen/structure").glob("*.json"):
    for group in read_json(structure).get("spawn_overrides", {}).values():
        for spawn in group.get("spawns", []):
            if "count" not in spawn or "minCount" in spawn or "maxCount" in spawn:
                fail(f"Legacy spawn schema in {structure.name}")
for processor in (DATA / "data/forager/worldgen/processor_list").glob("*.json"):
    for key, value in walk(read_json(processor)):
        if key == "output_state" and isinstance(value, dict) and ("id" not in value or "Name" in value):
            fail(f"Legacy block-state schema in {processor.name}")

catalog = (JAVA / "com/skyborn/forager/paper/magic/SpellCatalog.java").read_text(encoding="utf-8")
spells = set(re.findall(r'(?:wand|staff|capstone)\("([^"]+)"', catalog))
spells.update(re.findall(r'new SpellDefinition\("([^"]+)"', catalog))
for spell in spells:
    if not (RES / "assets/forager/items" / f"scroll_{spell}.json").is_file():
        fail(f"Spell has no scroll model: {spell}")

magic_service = (JAVA / "com/skyborn/forager/paper/magic/MagicService.java").read_text(encoding="utf-8")
implemented = set(re.findall(r'"([a-z_]+)"', magic_service[magic_service.index("switch (id)"):magic_service.index("private LivingEntity target")]))
for spell in sorted(spells - implemented):
    fail(f"Spell has no runtime effect: {spell}")

# Resolve custom configured-feature and template-pool references.
for placed in (DATA / "data/forager/worldgen/placed_feature").glob("*.json"):
    feature = read_json(placed).get("feature", "")
    if isinstance(feature, str) and feature.startswith("forager:"):
        target = DATA / "data/forager/worldgen/feature" / f"{feature.split(':', 1)[1]}.json"
        if not target.is_file():
            fail(f"{placed.relative_to(ROOT)} references missing feature {feature}")

for pool_file in (DATA / "data/forager/worldgen/template_pool").rglob("*.json"):
    pool = read_json(pool_file)
    for element in pool.get("elements", []):
        location = element.get("element", {}).get("location", "")
        if isinstance(location, str) and location.startswith("forager:"):
            structure = DATA / "data/forager/structure" / f"{location.split(':', 1)[1]}.nbt"
            if not structure.is_file():
                fail(f"{pool_file.relative_to(ROOT)} references missing structure {location}")

# Guard release-critical regressions found during the complete audit.
plugin_source = (JAVA / "com/skyborn/forager/paper/ForagerPaperPlugin.java").read_text(encoding="utf-8")
wagon_source = (JAVA / "com/skyborn/forager/paper/wagon/WagonService.java").read_text(encoding="utf-8")
listener_source = (JAVA / "com/skyborn/forager/paper/listener/GameplayListener.java").read_text(encoding="utf-8")
if "runTaskTimerAsynchronously(this, profiles::saveAll" in plugin_source:
    fail("Player profiles must not be serialized concurrently with main-thread mutations")
if 'List.of(wagon.contents())' in wagon_source:
    fail("Wagon storage serialization must preserve null inventory slots")
if 'focus.level(affinity) >= 8' not in listener_source:
    fail("Arcane Workbench must reject shard contributions at maximum affinity")
if "new ShardOreService(oreTracker)" not in plugin_source:
    fail("Paper shard ore generation is not registered")

required = [
    ROOT / "src/main/resources/paper-plugin.yml",
    ROOT / "src/main/resources/datapack/pack.mcmeta",
    ROOT / "src/main/java/com/skyborn/forager/paper/ForagerPaperBootstrap.java",
    ROOT / "src/main/resources/config.yml",
    ROOT / "README.md",
    ROOT / "START_HERE.md",
    ROOT / ".github/workflows/build.yml",
]
for file in required:
    if not file.is_file():
        fail(f"Required release file is missing: {file.relative_to(ROOT)}")

# paper-plugin.yml silently replaces plugin.yml when both exist, so a leftover plugin.yml would hide the real descriptor.
if (ROOT / "src/main/resources/plugin.yml").exists():
    fail("plugin.yml must not coexist with paper-plugin.yml; Paper ignores it and its commands/permissions are not loaded")
descriptor = (ROOT / "src/main/resources/paper-plugin.yml").read_text(encoding="utf-8")
if "bootstrapper: com.skyborn.forager.paper.ForagerPaperBootstrap" not in descriptor:
    fail("paper-plugin.yml must declare the datapack bootstrapper")
if 'DATAPACK_RESOURCE = "/datapack"' not in (JAVA / "com/skyborn/forager/paper/ForagerPaperBootstrap.java").read_text(encoding="utf-8"):
    fail("Bootstrapper must discover the bundled /datapack resource folder")

if errors:
    print("FORAGER Paper validation failed:", file=sys.stderr)
    for error in errors:
        print(f" - {error}", file=sys.stderr)
    raise SystemExit(1)

print(f"FORAGER Paper validation passed: {len(index)} item models, {len(spells)} spells, {len(json_files)} JSON files, {len(list((DATA / 'data/forager/structure').rglob('*.nbt')))} structures.")
