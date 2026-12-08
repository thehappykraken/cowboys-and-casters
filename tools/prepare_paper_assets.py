#!/usr/bin/env python3
"""Convert the recovered Fabric resources into Paper/vanilla-client distributions."""
from __future__ import annotations

import gzip
import json
import shutil
import struct
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
RESOURCE = ROOT / "src/main/resources/resource-pack"
DATA = ROOT / "src/main/resources/datapack"

ORE_BLOCKS = {
    "forager:flame_shard_ore": "minecraft:orange_glazed_terracotta",
    "forager:frost_shard_ore": "minecraft:light_blue_glazed_terracotta",
    "forager:wind_shard_ore": "minecraft:lime_glazed_terracotta",
    "forager:light_shard_ore": "minecraft:yellow_glazed_terracotta",
    "forager:defense_shard_ore": "minecraft:blue_glazed_terracotta",
    "forager:blast_shard_ore": "minecraft:red_glazed_terracotta",
    "forager:strike_shard_ore": "minecraft:purple_glazed_terracotta",
    "forager:darkness_shard_ore": "minecraft:black_glazed_terracotta",
}
BLOCKS = {**ORE_BLOCKS, "forager:ancient_evertorch": "minecraft:pearlescent_froglight"}
SHARD_CARRIERS = {
    "flame_shard": "minecraft:redstone",
    "frost_shard": "minecraft:prismarine_crystals",
    "wind_shard": "minecraft:emerald",
    "light_shard": "minecraft:glowstone_dust",
    "defense_shard": "minecraft:lapis_lazuli",
    "blast_shard": "minecraft:blaze_powder",
    "strike_shard": "minecraft:amethyst_shard",
    "darkness_shard": "minecraft:echo_shard",
}


def carrier(item_id: str) -> str:
    item_id = item_id.removeprefix("forager:")
    if item_id in SHARD_CARRIERS:
        return SHARD_CARRIERS[item_id]
    if item_id.endswith("_wand"):
        return "minecraft:blaze_rod"
    if item_id.endswith("_staff") or item_id == "staff_of_the_pact_keeper":
        return "minecraft:stick"
    if item_id.endswith("_orb"):
        return "minecraft:ender_eye"
    if item_id.startswith("scroll_") or item_id in {"spell_scroll", "deepvault_survey"}:
        return "minecraft:paper"
    if "trim_template" in item_id:
        return "minecraft:netherite_upgrade_smithing_template"
    if "blade" in item_id:
        return "minecraft:diamond_sword"
    if item_id in {"obsidian_messenger", "aurelian_sunrise"}:
        return "minecraft:mace"
    if item_id == "arcane_hood":
        return "minecraft:leather_helmet"
    if item_id in {"arcane_robe", "aurelian_fieldplate"}:
        return "minecraft:leather_chestplate"
    if item_id.endswith("_shard"):
        return "minecraft:amethyst_shard"
    return "minecraft:paper"


def pack_meta() -> None:
    (RESOURCE / "pack.mcmeta").write_text(json.dumps({"pack": {"pack_format": 88.0, "description": "FORAGER: The Lost Ages Paper visuals"}}, indent=2) + "\n")
    (DATA / "pack.mcmeta").write_text(json.dumps({"pack": {"pack_format": 107.1, "description": "FORAGER: The Lost Ages structures and world generation"}}, indent=2) + "\n")
    icon = RESOURCE / "assets/forager/icon.png"
    if icon.exists():
        shutil.copy2(icon, RESOURCE / "pack.png")


def flatten_visual(source_name: str, output_name: str) -> None:
    source = RESOURCE / "assets/forager/models/visual" / f"{source_name}.json"
    if not source.exists():
        return
    if output_name.startswith("npc_"):
        # New character assets are generated separately by prepare_player_npcs.py.
        return
    if output_name=="sentinel_entity":
        from prepare_entity_models import entity_model
        entity_model(source_name,output_name,1.5)
        return
    original = json.loads(source.read_text())
    elements = []
    for part in original.get("parts", {}).values():
        elements.extend(part.get("elements", []))
    model = {
        "textures": {"atlas": original["texture"]},
        "elements": elements,
        "display": {
            "fixed": {"rotation": [0, 180, 0], "translation": [0, 0, 0], "scale": [1, 1, 1]},
            "ground": {"rotation": [0, 0, 0], "translation": [0, 3, 0], "scale": [0.5, 0.5, 0.5]},
        },
    }
    model_path = RESOURCE / "assets/forager/models/item" / f"{output_name}.json"
    model_path.write_text(json.dumps(model, separators=(",", ":")) + "\n")
    item_path = RESOURCE / "assets/forager/items" / f"{output_name}.json"
    item_path.write_text(json.dumps({"model": {"type": "minecraft:model", "model": f"forager:item/{output_name}"}}, separators=(",", ":")) + "\n")


def internal_models() -> None:
    for source, output in {
        "wagon": "wagon_entity",
        "breach_sentinel": "sentinel_entity",
        "forge_doors": "forge_doors_entity",
        "npc_orin": "npc_orin",
        "npc_mine_foreman": "npc_mine_foreman",
        "npc_blacksmith": "npc_blacksmith",
        "npc_arcanist": "npc_arcanist",
        "npc_spellweaver": "npc_spellweaver",
        "npc_stable_keeper": "npc_stable_keeper",
    }.items():
        flatten_visual(source, output)
    conduit = RESOURCE / "assets/forager/items/conduit_entity.json"
    conduit.write_text(json.dumps({"model": {"type": "minecraft:model", "model": "forager:block/sigil_beacon_2"}}, separators=(",", ":")) + "\n")


def reserve_ore_textures() -> None:
    target = RESOURCE / "assets/minecraft/textures/block"
    target.mkdir(parents=True, exist_ok=True)
    colors = {"flame": "orange", "frost": "light_blue", "wind": "lime", "light": "yellow", "defense": "blue", "blast": "red", "strike": "purple", "darkness": "black"}
    for affinity, color in colors.items():
        source = RESOURCE / "assets/forager/textures/block" / f"{affinity}_shard_ore.png"
        if source.exists():
            shutil.copy2(source, target / f"{color}_glazed_terracotta.png")


def replace_nbt_strings(path: Path) -> None:
    raw = gzip.decompress(path.read_bytes())
    for old, new in BLOCKS.items():
        old_bytes, new_bytes = old.encode(), new.encode()
        raw = raw.replace(struct.pack(">H", len(old_bytes)) + old_bytes, struct.pack(">H", len(new_bytes)) + new_bytes)
    path.write_bytes(gzip.compress(raw, mtime=0))


def replace_values(value):
    if isinstance(value, dict):
        return {key: replace_values(child) for key, child in value.items()}
    if isinstance(value, list):
        return [replace_values(child) for child in value]
    if isinstance(value, str):
        return BLOCKS.get(value, value)
    return value


def convert_loot(value):
    if isinstance(value, dict):
        result = {key: convert_loot(child) for key, child in value.items()}
        if result.get("type") == "minecraft:item" and str(result.get("name", "")).startswith("forager:"):
            custom_id = result["name"].split(":", 1)[1]
            result["name"] = carrier(custom_id)
            functions = list(result.get("functions", []))
            functions.append({"function": "minecraft:set_components", "components": {
                "minecraft:item_model": f"forager:{custom_id}",
                "minecraft:custom_data": {"PublicBukkitValues": {"forager:item_id": custom_id, "forager:item_revision": 0}},
            }})
            result["functions"] = functions
        return result
    if isinstance(value, list):
        return [convert_loot(child) for child in value]
    return value


def convert_item_tag(data):
    """Paper items are vanilla carriers, so registry item tags must name those carriers."""
    values = []
    for value in data.get("values", []):
        if isinstance(value, str) and value.startswith("forager:"):
            value = carrier(value)
        elif isinstance(value, dict) and str(value.get("id", "")).startswith("forager:"):
            value = {**value, "id": carrier(value["id"])}
        if value not in values:
            values.append(value)
    data["values"] = values
    return data


def data_pack() -> None:
    for path in (DATA / "data/forager/structure").rglob("*.nbt"):
        replace_nbt_strings(path)
    for path in DATA.rglob("*.json"):
        data = json.loads(path.read_text())
        data = replace_values(data)
        if "/loot_table/" in path.as_posix():
            data = convert_loot(data)
        if "/tags/item/" in path.as_posix():
            data = convert_item_tag(data)
        path.write_text(json.dumps(data, indent=2) + "\n")
    # Paper registers recipes and advancements itself; Fabric registry item references are invalid on Paper.
    shutil.rmtree(DATA / "data/forager/recipe", ignore_errors=True)
    shutil.rmtree(DATA / "data/forager/advancement", ignore_errors=True)
    shutil.rmtree(DATA / "data/forager/loot_table/blocks", ignore_errors=True)


def main() -> None:
    pack_meta()
    internal_models()
    reserve_ore_textures()
    data_pack()
    print("Prepared Paper resource pack and data pack.")


if __name__ == "__main__":
    main()
