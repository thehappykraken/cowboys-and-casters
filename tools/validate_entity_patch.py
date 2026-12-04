"""Validate the shipped entity geometry and restored artwork, not source-code keywords."""
from pathlib import Path
import json,hashlib
root=Path(__file__).resolve().parents[1]
assets=root/'src/main/resources/resource-pack/assets/forager'
count=0
for name in ['sentinel_entity',*[f'npc_{n}' for n in ['orin','mine_foreman','blacksmith','arcanist','spellweaver','stable_keeper']]]:
 model=json.loads((assets/'models/item'/f'{name}.json').read_text())
 elements=model['elements'];assert elements
 for e in elements:
  assert all(-16<=c<=32 for k in ['from','to']for c in e[k]),name
  assert all(e['from'][i]<=e['to'][i] for i in range(3)),name
 assert abs(min(e['from'][1] for e in elements)-8)<.0001,name+' feet origin'
 assert abs(max(e['to'][1] for e in elements)-32)<.0001,name+' normalized height'
 assert len({tuple(e['from']) for e in elements})>10,name+' collapsed geometry'
 count+=1
# Inventory illustrations restored from original release; worn UVs are validated separately.
expected=json.loads((root/'tools/original-clothing-hashes.json').read_text())
for name,digest in expected.items():
 assert hashlib.sha256((assets/'textures/item'/name).read_bytes()).hexdigest()==digest,name
print(f'Entity patch validation passed: {count} grounded, bounded models; original clothing illustrations verified.')
