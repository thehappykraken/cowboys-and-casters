#!/usr/bin/env python3
"""Validate the shipped entity geometry and restored artwork, not source-code keywords."""
import hashlib
import json
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
ASSETS = ROOT / 'src/main/resources/resource-pack/assets/forager'
NPC_NAMES = ['orin', 'mine_foreman', 'blacksmith', 'arcanist', 'spellweaver', 'stable_keeper']


def check(condition, description):
    if not condition:
        raise SystemExit('Entity patch validation failed: ' + description)


def read_json(path):
    return json.loads(path.read_text())


def registered_sprites():
    atlas = read_json(ASSETS.parent / 'minecraft/atlases/items.json')
    return {source.get('sprite', source.get('resource')) for source in atlas['sources'] if source['type'] == 'minecraft:single'}


def validate_entity_model(name, registered):
    model = read_json(ASSETS / 'models/item' / f'{name}.json')
    key = 'atlas' if name == 'sentinel_entity' else 'outfit'
    sprite = model['textures'][key]
    check(sprite in registered, name + ' uses unregistered item sprite: ' + sprite)
    namespace, texture = sprite.split(':', 1)
    png = ASSETS.parent / namespace / 'textures' / f'{texture}.png'
    check(png.read_bytes().startswith(b'\x89PNG\r\n\x1a\n'), name + ' palette is missing or not PNG')
    elements = model['elements']
    check(bool(elements), name + ' has no elements')
    for element in elements:
        check(all(face['texture'] == '#' + key for face in element['faces'].values()), name + ' unresolved face texture')
        check(all(-16 <= c <= 32 for k in ['from', 'to'] for c in element[k]), name + ' element outside bounds')
        check(all(element['from'][i] <= element['to'][i] for i in range(3)), name + ' inverted element')
        check(all(0 <= v <= 16 for face in element['faces'].values() for v in face['uv']), name + ' UV outside texture')
    check(abs(min(e['from'][1] for e in elements) - 8) < .0001, name + ' feet origin')
    check(abs(max(e['to'][1] for e in elements) - 32) < .0001, name + ' normalized height')
    check(len({tuple(e['from']) for e in elements}) > 10, name + ' collapsed geometry')


def validate_hat(registered):
    hat = read_json(ASSETS / 'models/item/cowboy_hat.json')
    check(hat['textures']['outfit'] in registered, 'cowboy hat uses unregistered item sprite')
    check(len(hat['elements']) >= 5 and 'head' in hat['display'], 'cowboy hat is wearable')
    for element in hat['elements']:
        check(all(-16 <= v <= 32 for k in ('from', 'to') for v in element[k]), 'cowboy hat element outside bounds')
        check(all(a < b for a, b in zip(element['from'], element['to'])), 'cowboy hat element is degenerate')
        for face in element['faces'].values():
            check(face['texture'] == '#outfit' and all(0 <= v <= 16 for v in face['uv']), 'cowboy hat face texture or UV')


def validate_original_illustrations():
    """Inventory illustrations restored from the original release; worn UVs are validated separately."""
    expected = read_json(ROOT / 'tools/original-clothing-hashes.json')
    for name, digest in expected.items():
        check(hashlib.sha256((ASSETS / 'textures/item' / name).read_bytes()).hexdigest() == digest, name + ' differs from the original illustration')


def main():
    registered = registered_sprites()
    check('forager:item/visual/materials' in registered, 'shared palette must be registered in items atlas')
    names = ['sentinel_entity', *[f'npc_{n}' for n in NPC_NAMES]]
    for name in names:
        validate_entity_model(name, registered)
    validate_hat(registered)
    validate_original_illustrations()
    print(f'Entity patch validation passed: {len(names)} grounded, bounded models with registered item-atlas sprites; wearable hat and original clothing illustrations verified.')


main()
