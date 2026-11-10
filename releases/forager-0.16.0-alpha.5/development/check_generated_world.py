"""Check generated structures and Burial Vault walkability in saved Paper chunks."""
from collections import Counter, deque
from functools import lru_cache
from pathlib import Path
import json, sys
from nbt import read_chunk, at

region=Path(sys.argv[1])
locations=json.loads(Path(sys.argv[2]).read_text())
@lru_cache(maxsize=240)
def chunk(x,z):return read_chunk(region,x,z)

def intersects(box,cx,cz):
    return box[0]//16<=cx<=box[3]//16 and box[2]//16<=cz<=box[5]//16
def inside(box,p):
    return all(box[i]<=p[i]<=box[i+3] for i in range(3))
def saved_blocks(p):
    x,y,z=p
    c=chunk(x//16,z//16)
    if not c or c['Status']!='minecraft:full':raise ValueError(f'Chunk not fully generated at {p}')
    return at(c,x,y,z).removeprefix('minecraft:')
def location(part,x,y,z):
    rot=part['rotation']
    a,b={'NONE':(x,z),'CLOCKWISE_90':(-z,x),'CLOCKWISE_180':(-x,-z),'COUNTERCLOCKWISE_90':(z,-x)}[rot]
    return a+part['PosX'],y+part['PosY'],b+part['PosZ']
def piece_data(p):
    box=p['BB'];bx0,by0,bz0,bx1,by1,bz1=box
    count=Counter();loot=[]
    for cx in range(bx0//16,bx1//16+1):
        for cz in range(bz0//16,bz1//16+1):
            c=chunk(cx,cz)
            if not c or c['Status']!='minecraft:full':raise ValueError(f'Missing fully generated chunk {(cx,cz)} in {box}')
            for be in c.get('block_entities',[]):
                pos=(be['x'],be['y'],be['z'])
                if inside(box,pos) and be.get('LootTable','').startswith('forager:'):
                    loot.append({'table':be['LootTable'],'at':list(pos),'block':saved_blocks(pos)})
            for x in range(max(bx0,cx*16),min(bx1,cx*16+15)+1):
                for z in range(max(bz0,cz*16),min(bz1,cz*16+15)+1):
                    for y in range(by0,by1+1):
                        count[at(c,x,y,z).removeprefix('minecraft:')]+=1
    signature={k:count[k] for k in ('cut_sandstone','smooth_sandstone_stairs','chiseled_sandstone','smooth_sandstone','end_stone_bricks','reinforced_deepslate') if count[k]}
    assert signature,f'No placed structure blocks in {box}'
    return {'template':p['pool_element']['location'],'box':list(box),'blocks':signature,'loot':loot}
def accessible(parts,pieces):
    air={'air','cave_air','void_air','short_grass','tall_grass','snow','dead_bush','fern','wall_torch','torch','vine','glow_lichen','hanging_roots','leaf_litter'}
    @lru_cache(maxsize=None)
    def get(p):return saved_blocks(p)
    def offset(p,dx,dy,dz):return p[0]+dx,p[1]+dy,p[2]+dz
    def clear(p):return get(p) in air
    def stand(p):return clear(p) and clear(offset(p,0,1,0)) and get(offset(p,0,-1,0)) not in air|{'water','lava','powder_snow','ladder'}
    def bfs(start,inside_area):
        assert stand(start),f'Cannot stand at {start}: '+str([get(offset(start,0,k,0)) for k in (-1,0,1)])
        visited={start:None};q=deque([start])
        while q:
            x,y,z=p=q.popleft()
            for dx,dz in ((1,0),(-1,0),(0,1),(0,-1)):
                for dy in (0,1,-1):
                    v=(x+dx,y+dy,z+dz)
                    if v in visited or not inside_area(v) or not stand(v):continue
                    if dy>0 and not clear((x,y+2,z)):continue
                    if dy<0 and not clear((v[0],y+1,v[2])):continue
                    visited[v]=p;q.append(v)
        return visited
    boxes=[p['BB'] for p in parts]
    entrance=parts[0]
    doors=[location(entrance,9,13,18),location(entrance,10,11,18)]
    # Start outdoors and prove the route goes through an entry stair. Trees
    # may shade the approach, so require a path onto the terrain, not open sky.
    lane=[location(entrance,x,10,z) for x in range(6,13) for z in range(14,22)]
    allowed={(p[0],p[2]) for p in lane}
    exterior={(p[0],p[2]) for p in (location(entrance,x,10,z) for x in range(6,13) for z in range(19,22))}
    reachable_door=None
    for door in doors:
        ext=bfs(door,lambda p:(p[0],p[2]) in allowed and door[1]-5<=p[1]<=door[1]+10)
        approaches=[p for p in ext if (p[0],p[2]) in exterior]
        if approaches:
            reachable_door=door
            break
    assert reachable_door is not None,f'No outside approach for doors {doors}'
    mouth=reachable_door
    accessible=bfs(mouth,lambda p:any(inside(box,p) for box in boxes))
    chamber=next(p for p in pieces if '/chamber_' in p['template'])
    chests=[p['at'] for p in chamber['loot'] if p['table']=='forager:chests/aurelian_burial_vault']
    assert len(chests)==3
    paths=[]
    for chest in chests:
        x,y,z=chest
        reaches=[(x+dx,y+dy,z+dz) for dx,dz in ((1,0),(-1,0),(0,1),(0,-1)) for dy in (-1,0,1) if (x+dx,y+dy,z+dz) in accessible]
        assert reaches,f'No interior walk from {mouth} to {chest}'
        route=[]
        cursor=reaches[0]
        while cursor is not None:
            route.append(cursor);cursor=accessible[cursor]
        assert all(any(inside(b,p) for p in route) for b in boxes),route
        paths.append({'chest':chest,'walking_steps':len(route)-1})
    return {'surface_doorway':list(mouth),'outside_approach':list(approaches[0]),'chest_paths':paths}
result=[]
for key,x,z in locations:
    sid='forager:'+key
    c=chunk(x//16,z//16)
    assert c and c['Status']=='minecraft:full',(key,x,z)
    start=c['structures']['starts'][sid]
    assert start['id']==sid
    pieces=[piece_data(p) for p in start['Children']]
    entry={'structure':sid,'locate_xz':[x,z],'pieces':pieces}
    if key=='aurelian_burial_vault':
        assert len(pieces)==3 and '/entrance' in pieces[0]['template'] and '/corridor_' in pieces[1]['template'] and '/chamber_' in pieces[2]['template']
        entry['traversal']=accessible(start['Children'],pieces)
    if key=='grand_arcanum_deepvault':
        assert len(pieces)==11 and any('/final_reliquary' in p['template'] and len([l for l in p['loot'] if l['table']=='forager:chests/deepvault_reliquary'])==3 for p in pieces)
    if key in ('aurelian_sunroad_shrine','aurelian_fallen_watchpost'):
        assert any(l['block']=='chest' for p in pieces for l in p['loot'])
        assert any(l['block']=='suspicious_sand' for p in pieces for l in p['loot'])
    result.append(entry)
print(json.dumps(result,indent=2))
