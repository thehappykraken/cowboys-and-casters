#!/usr/bin/env python3
"""Verify that the deployable JAR really contains the validated source datapack."""
import hashlib
import json
import struct
import zipfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
RES = ROOT / 'src/main/resources'
version = next(line.split('=', 1)[1] for line in (ROOT / 'gradle.properties').read_text().splitlines() if line.startswith('version='))
jar = ROOT / f'build/libs/forager-paper-{version}.jar'
pack = ROOT / f'build/distributions/forager-resource-pack-{version}.zip'
checks = []
def check(condition, description):
    if not condition:
        raise SystemExit('Distribution validation failed: ' + description)
    checks.append(description)
def dimensions(p):
    data = p.read_bytes()
    check(data[:8] == b'\x89PNG\r\n\x1a\n', f'PNG signature: {p.relative_to(RES)}')
    return struct.unpack('>II', data[16:24])

with zipfile.ZipFile(jar) as z:
    names = set(z.namelist())
    check('plugin.yml' not in names, 'Only the Paper plugin descriptor is present')
    release = json.loads(z.read('release.json'))
    check(release == json.loads((RES / 'release.json').read_text()), 'JAR semantic release metadata matches source')
    descriptor = z.read('paper-plugin.yml').decode()
    check(f"version: '{version}'" in descriptor, 'Descriptor contains the build version')
    check("api-version: '26.3'" in descriptor and 'bootstrapper: com.skyborn.forager.paper.ForagerPaperBootstrap' in descriptor, 'Paper 26.3 bootstrapper is declared')
    check(json.loads(z.read('datapack/pack.mcmeta'))['pack']['description'].startswith('FORAGER ' + release['release'] + ' |'), 'Embedded datapack label matches semantic release')
    check('com/skyborn/forager/paper/ForagerPaperBootstrap.class' in names, 'Bootstrap class is packaged')
    check('com/skyborn/forager/paper/world/StationCarrierPolicy.class' in names, 'Station migration is packaged')
    expected = {f'datapack/{p.relative_to(RES / "datapack").as_posix()}': p for p in (RES / 'datapack').rglob('*') if p.is_file()}
    actual = {n for n in names if n.startswith('datapack/') and not n.endswith('/')}
    check(actual == expected.keys(), 'Embedded datapack file inventory exactly matches source')
    check(all(z.read(n) == p.read_bytes() for n, p in expected.items()), 'Every embedded datapack byte matches validated source')
    check(not any(n.startswith('resource-pack/') for n in names), 'Client pack stays outside the plugin JAR')
with zipfile.ZipFile(pack) as z:
    metadata = json.loads(z.read('pack.mcmeta'))
    check(metadata['pack']['description'].startswith('FORAGER ' + release['release'] + ' |'), 'Resource pack label matches semantic release, including commit-ID builds')
    check(json.loads(z.read('forager-release.json')) == release, 'Java pack and JAR identify the same release and clothing revision')
    expected = {p.relative_to(RES / 'resource-pack').as_posix(): p for p in (RES / 'resource-pack').rglob('*') if p.is_file()}
    actual = {n for n in z.namelist() if not n.endswith('/')}
    check(actual == expected.keys(), 'Resource ZIP inventory matches source')
    check(all(z.read(n) == p.read_bytes() for n, p in expected.items()), 'Resource ZIP bytes match source')

textures = RES / 'resource-pack/assets/forager/textures'
check(not (RES / 'datapack/data/forager/worldgen/configured_feature').exists(), 'Legacy configured_feature directory is absent')
check(len(list((RES / 'datapack/data/forager/worldgen/feature').glob('*.json'))) == 8, 'Eight shard ore features use the 26.3 directory')
base_size = dimensions(textures / 'palettes/trim_base.png')
for name in ['flame', 'frost', 'wind', 'light', 'defense', 'blast', 'strike', 'darkness']:
    check(dimensions(textures / f'palettes/trim/{name}.png') == base_size, f'Trim palette dimensions match: {name}')
for mask in (textures / 'trims/entity').rglob('*.png'):
    metadata = json.loads(Path(str(mask) + '.mcmeta').read_text())
    check(metadata == {'palette': {'base_palette': 'forager:trim_base'}}, f'26.3 palette metadata: {mask.relative_to(textures)}')
check(not (RES / 'resource-pack/assets/minecraft/atlases/armor_trims.json').exists(), 'Obsolete armor trim atlas is absent')
companion = json.loads((ROOT / 'bedrock-clothing/manifest.json').read_text())
check(companion['header']['name'] == 'FORAGER ' + release['release'].split('0.16.0-')[-1] + ' Clothing', 'Experimental Bedrock pack label matches release')
result = {'result': 'PASS', 'checks': checks, 'artifacts': {str(p.relative_to(ROOT)): {'sha256': hashlib.sha256(p.read_bytes()).hexdigest(), 'sha1': hashlib.sha1(p.read_bytes()).hexdigest(), 'size_bytes': p.stat().st_size} for p in [jar, pack]}}
(ROOT / 'build/distribution-validation.json').write_text(json.dumps(result, indent=2) + '\n')
print(f'Distribution validation passed: {len(checks)} checks.')
