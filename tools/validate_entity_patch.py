"""Validate the shipped entity geometry and restored artwork, not source-code keywords."""
from pathlib import Path
import json,hashlib
root=Path(__file__).resolve().parents[1]
assets=root/'src/main/resources/resource-pack/assets/forager'
atlas=json.loads((assets.parent/'minecraft/atlases/items.json').read_text())
registered={source.get('sprite',source.get('resource')) for source in atlas['sources'] if source['type']=='minecraft:single'}
assert 'forager:item/visual/materials' in registered, 'shared palette must be registered in items atlas'
count=0
for name in ['sentinel_entity',*[f'npc_{n}' for n in ['orin','mine_foreman','blacksmith','arcanist','spellweaver','stable_keeper']]]:
 model=json.loads((assets/'models/item'/f'{name}.json').read_text())
 key='atlas' if name=='sentinel_entity' else 'outfit'
 sprite=model['textures'][key]
 assert sprite in registered,name+' uses unregistered item sprite: '+sprite
 ns,texture=sprite.split(':',1)
 png=assets.parent/ns/'textures'/f'{texture}.png'
 assert png.read_bytes().startswith(b'\x89PNG\r\n\x1a\n'),name+' palette is missing or not PNG'
 for e in model['elements']:
  assert all(face['texture']=='#'+key for face in e['faces'].values()),name+' unresolved face texture'
 elements=model['elements'];assert elements
 for e in elements:
  assert all(-16<=c<=32 for k in ['from','to']for c in e[k]),name
  assert all(e['from'][i]<=e['to'][i] for i in range(3)),name
  assert all(0<=v<=16 for face in e['faces'].values() for v in face['uv']),name
 assert abs(min(e['from'][1] for e in elements)-8)<.0001,name+' feet origin'
 assert abs(max(e['to'][1] for e in elements)-32)<.0001,name+' normalized height'
 assert len({tuple(e['from']) for e in elements})>10,name+' collapsed geometry'
 count+=1
hat=json.loads((assets/'models/item/cowboy_hat.json').read_text())
assert hat['textures']['outfit'] in registered
assert len(hat['elements'])>=5 and 'head' in hat['display']
for e in hat['elements']:
 assert all(-16<=v<=32 for k in ('from','to') for v in e[k])
 assert all(a<b for a,b in zip(e['from'],e['to']))
 for face in e['faces'].values():
  assert face['texture']=='#outfit' and all(0<=v<=16 for v in face['uv'])
# Inventory illustrations restored from original release; worn UVs are validated separately.
expected=json.loads((root/'tools/original-clothing-hashes.json').read_text())
for name,digest in expected.items():
 assert hashlib.sha256((assets/'textures/item'/name).read_bytes()).hexdigest()==digest,name
print(f'Entity patch validation passed: {count} grounded, bounded models with registered item-atlas sprites; wearable hat and original clothing illustrations verified.')
