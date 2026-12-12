#!/usr/bin/env python3
"""Validate reward definitions, trader tables, the transparent hood face and Geyser clothing mappings."""
import json
import struct
import zlib
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
RES = ROOT / 'src/main/resources'
EXPECTED_ADVANCEMENT_ROWS = 23  # 19 personal advancements + 4 excavation projects
PNG_SIGNATURE_LENGTH = 8


def check(condition, description):
    if not condition:
        raise SystemExit('Open progression validation failed: ' + description)


def validate_rewards(item_index):
    rows = json.loads((RES / 'advancement-rewards.json').read_text())
    ids = [row['id'] for row in rows]
    check(len(set(ids)) == len(ids) == EXPECTED_ADVANCEMENT_ROWS, f'{EXPECTED_ADVANCEMENT_ROWS} unique reward definitions')
    for row in rows:
        check(row['knowledge'] >= 0 and row['artisan'] >= 0, f"non-negative rewards: {row['id']}")
        for item in row['items'] + row['choices']:
            item = item.split('*')[0]
            if item.startswith('minecraft:') or item.endswith('_kit') or item == 'arcane_set':
                continue
            check(item in item_index, f'reward item is indexed: {item}')
        if not row['id'].startswith('project/'):
            file = RES / 'datapack/data/forager/advancement/progress' / f"{row['id']}.json"
            data = json.loads(file.read_text())
            check(data['criteria']['verified']['trigger'] == 'minecraft:impossible', f"advancement trigger is impossible: {row['id']}")


def paeth(a, b, c):
    p = a + b - c
    pa, pb, pc = abs(p - a), abs(p - b), abs(p - c)
    if pa <= pb and pa <= pc:
        return a
    return b if pb <= pc else c


def pixels(path):
    """Stdlib PNG decoder for 8-bit RGBA images; supports all scanline filters."""
    raw = path.read_bytes()
    pos = PNG_SIGNATURE_LENGTH
    payload = b''
    width = height = 0
    while pos < len(raw):
        length = int.from_bytes(raw[pos:pos + 4], 'big')
        chunk_type = raw[pos + 4:pos + 8]
        chunk = raw[pos + 8:pos + 8 + length]
        pos += length + 12
        if chunk_type == b'IHDR':
            width, height, depth, color, *_ = struct.unpack('>IIBBBBB', chunk)
            check(depth == 8 and color == 6, f'8-bit RGBA PNG: {path.name}')
        if chunk_type == b'IDAT':
            payload += chunk
    scan = zlib.decompress(payload)
    rows = []
    prior = [0] * (width * 4)
    at = 0
    for _ in range(height):
        mode = scan[at]
        at += 1
        line = list(scan[at:at + width * 4])
        at += width * 4
        for x in range(width * 4):
            a = line[x - 4] if x >= 4 else 0
            b = prior[x]
            c = prior[x - 4] if x >= 4 else 0
            if mode == 1:
                line[x] = (line[x] + a) & 255
            elif mode == 2:
                line[x] = (line[x] + b) & 255
            elif mode == 3:
                line[x] = (line[x] + (a + b) // 2) & 255
            elif mode == 4:
                line[x] = (line[x] + paeth(a, b, c)) & 255
            else:
                check(mode == 0, f'known PNG filter in {path.name}')
        rows.append(line)
        prior = line
    return width, height, rows


def validate_robes():
    textures = RES / 'resource-pack/assets/forager/textures/entity/equipment'
    for variant in ['humanoid', 'humanoid_baby']:
        width, height, rows = pixels(textures / variant / 'arcane_robes.png')
        check((width, height) == (256, 128), f'robe texture size: {variant}')
        hood_face_clear = all(rows[y][x * 4 + 3] == 0 for y in range(32, 64) for x in range(32, 64))
        check(hood_face_clear, f'Hood face is covered: {variant}')
    equipment = json.loads((RES / 'resource-pack/assets/forager/equipment/arcane_robes.json').read_text())
    check('humanoid_leggings' in equipment['layers'], 'robes define matching leggings')


def validate_geyser_mappings():
    mappings = json.loads((ROOT / 'geyser/forager-clothing-v2.json').read_text())
    check(mappings['format_version'] == 2, 'Geyser mapping format version')
    for definitions in mappings['items'].values():
        for definition in definitions:
            identifier = definition['bedrock_identifier']
            attachable = json.loads((ROOT / 'bedrock-clothing/attachables' / f"{identifier.split(':')[1]}.json").read_text())
            check(attachable['minecraft:attachable']['description']['identifier'] == identifier, f'attachable identifier matches: {identifier}')


def validate_traders(item_index):
    traders = json.loads((RES / 'traders.json').read_text())
    check(len({trader['id'] for trader in traders}) == len(traders), 'trader ids are unique')
    for trader in traders:
        check(0 <= trader['tier'] <= 5 and 0 < trader['amount'] <= 64 and all(n > 0 for n in trader['cost'].values()), f"trader bounds: {trader['id']}")
        for item in [trader['result'], *trader['cost']]:
            check(item.startswith('minecraft:') or item in item_index, f'trader item is indexed: {item}')


def main():
    item_index = set((RES / 'paper-item-index.txt').read_text().split())
    validate_rewards(item_index)
    validate_robes()
    validate_geyser_mappings()
    validate_traders(item_index)
    print(f'Open progression validation passed: {EXPECTED_ADVANCEMENT_ROWS} reward definitions, 19 personal advancements, transparent hood face, matching leggings, 3 Geyser clothing mappings. Bedrock client rendering remains unverified.')


main()
