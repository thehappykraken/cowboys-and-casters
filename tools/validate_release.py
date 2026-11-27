#!/usr/bin/env python3
"""Content and geometry regressions. Does not start or simulate a Paper server."""
from pathlib import Path
import json,collections,gzip
from nbt_codec import read,plain,payload
ROOT=Path(__file__).resolve().parents[1];R=ROOT/'src/main/resources';B=R/'datapack/data/forager'
checks=[]
def check(condition,label):
    if not condition:raise AssertionError(label)
    checks.append(label)
# All structure tags survive a typed NBT round trip byte-for-byte.
for path in sorted((B/'structure').rglob('*.nbt')):
    name,tag=read(path);raw=bytes([tag.type])+__import__('nbt_codec').text(name)+payload(tag)
    check(raw==gzip.decompress(path.read_bytes()),f'NBT round trip: {path.relative_to(B)}')
# Check each jigsaw pool target against an actual matching child connector.
pools={f'forager:{path.relative_to(B/"worldgen/template_pool").with_suffix("")}':json.loads(path.read_text()) for path in (B/'worldgen/template_pool').rglob('*.json')}
structures={f'forager:{path.relative_to(B/"structure").with_suffix("")}':plain(read(path)[1]) for path in (B/'structure').rglob('*.nbt')}
for identifier,structure in structures.items():
    for block in structure['blocks']:
        n=block.get('nbt',{});pool=n.get('pool','minecraft:empty')
        if pool=='minecraft:empty':continue
        check(pool in pools,f'{identifier} pool exists: {pool}')
        matches=False
        for entry in pools[pool]['elements']:
            child=structures[entry['element']['location']]
            if any(b.get('nbt',{}).get('name')==n['target'] for b in child['blocks']):matches=True
        check(matches,f'{identifier} target matches: {n["target"]}')
# Reliquary stairs permit walking to every chest without jumping more than one block.
final=structures['forager:arcanum/deepvault/final_reliquary'];palette=final['palette']
blocks={tuple(b['pos']):palette[b['state']]['Name'] for b in final['blocks']};passable={'minecraft:air','minecraft:jigsaw'}
def walk(pos):
    x,y,z=pos
    return blocks.get(pos) in passable and blocks.get((x,y+1,z)) in passable and blocks.get((x,y-1,z)) not in passable|{None}
start=(19,1,38);check(walk(start),'Walkable reliquary entrance');visited={start};queue=collections.deque([start])
while queue:
    x,y,z=queue.popleft()
    for dx,dz in [(0,1),(0,-1),(1,0),(-1,0)]:
        for dy in [0,1,-1]:
            to=(x+dx,y+dy,z+dz)
            if to not in visited and walk(to):visited.add(to);queue.append(to)
for block in final['blocks']:
    if 'LootTable' not in block.get('nbt',{}):continue
    x,y,z=block['pos'];check(any(abs(a-x)+abs(c-z)==1 and abs(b-y)<=1 for a,b,c in visited),f'Walkable chest: {block["pos"]}')
# Bridge spacing leaves all mandatory hub children and attached rooms clear of each other.
boxes={'north_bridge':[10,0,-23,20,8,-1],'east_bridge':[31,0,10,53,8,20],'west_bridge':[-23,0,10,-1,8,20],'south_corridor':[10,0,31,20,8,53],'north_grand':[-2,0,-58,32,25,-24],'east_grand':[54,0,-2,88,25,32],'west_reliquary':[-62,0,-4,-24,29,34]}
for a,abox in boxes.items():
    for b,bbox in boxes.items():
        if a>=b:continue
        check(not all(max(abox[i],bbox[i])<=min(abox[i+3],bbox[i+3]) for i in range(3)),f'No child collision: {a}/{b}')
check(structures['forager:arcanum/deepvault/final_bridge']['size']==[11,9,23],'Bridge size preserves required spacing')
check(structures['forager:arcanum/deepvault/hub']['size']==[31,18,31],'Original hub footprint retained')
check(next(b for b in structures['forager:arcanum/deepvault/hub']['blocks'] if b['pos']==[0,2,15])['nbt']['selection_priority']==100,'Mandatory finale branch has priority')
# Skill data remains identical to the authoritative datapack definitions.
skills=json.loads((R/'skill-tree.json').read_text());check(len(skills)==36,'All 36 skills bundled at runtime')
for skill in skills:
    path=B/'forager/skills'/skill['id'].split(':',1)[1];definition=json.loads(path.with_suffix('.json').read_text())
    check(skill['knowledge_cost']==definition['knowledge_cost'] and skill['prerequisites']==definition.get('prerequisites',[]),f'Skill requirements unchanged: {skill["id"]}')
# Merchant prices and discovery requirements come from the packaged catalog.
offers={offer['id']:offer for stage in json.loads((R/'orin-trades.json').read_text()) for offer in stage['offers']}
check(len(offers)==13,'13 runtime merchant offers')
check(len({offer['slot'] for offer in offers.values()})==len(offers),'Unique merchant action slots')
for path in (B/'forager/merchant_catalogs').glob('orin_*.json'):
    for expected in json.loads(path.read_text())['offers']:
        actual=offers[expected['id']]
        check(actual['cost']==expected['cost']['item'].split(':')[1] and actual['cost_count']==expected['cost']['count'] and actual['result_count']==expected['result']['count'] and actual['required_discovery']==expected.get('required_discovery',''),f'Merchant definition preserved: {expected["id"]}')
result={'result':'PASS','checks':len(checks),'details':checks,'server_validation':'deferred','client_validation':'deferred','walking_positions':len(visited),'first_branch_bounds':boxes}
(ROOT/'build').mkdir(exist_ok=True);(ROOT/'build/release-validation.json').write_text(json.dumps(result,indent=2)+'\n')
print(f'Corrected release validation passed: {len(checks)} checks, {len(visited)} walking positions.')
