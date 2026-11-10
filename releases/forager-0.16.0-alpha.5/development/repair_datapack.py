"""Repair world generation in the exact tested alpha.1 datapack."""
from pathlib import Path
from zipfile import ZipFile, ZIP_DEFLATED, ZipInfo
import hashlib, json, sys
from nbt import read_nbt, write_template
source,target=map(Path,sys.argv[1:])
assert hashlib.sha256(source.read_bytes()).hexdigest()=='eefdaae6cdd32a68b5f75cce4f08a4ca8900ccea9ee78858209001b0dcc8f923'
prefix='data/forager/structure/aurelian/burial_vault/'
def states(n):
    def state(name,**props):
        d={'Name':'minecraft:'+name}
        if props:d['Properties']=props
        if d not in n['palette']:n['palette'].append(d)
        return n['palette'].index(d)
    return state

def write(n):
    palette=[]
    indexes=[]
    for p in n['palette']:
        if p not in palette:palette.append(p)
        indexes.append(palette.index(p))
    for v in n['blocks']:v['state']=indexes[v['state']]
    n['palette']=palette
    data=write_template(n)
    assert read_nbt(data)==n
    return data

with ZipFile(source) as zin:
    edited={}
    for name in ('entrance','corridor_1','corridor_2','chamber_1','chamber_2'):
        f=prefix+name+'.nbt'; n=read_nbt(zin.read(f)); state=states(n)
        jigsaws=[b for b in n['blocks'] if n['palette'][b['state']]['Name']=='minecraft:jigsaw']
        assert len(jigsaws)==(2 if name.startswith('corridor') else 1) and not n['entities']
        for j in jigsaws:j['nbt']['final_state']='minecraft:air'
        if name=='entrance':
            for p in n['palette']:
                if p['Name']=='forager:aurelian_vault_marker':p['Name']='minecraft:chiseled_sandstone'
            j=jigsaws[0]
            # Shift the entrance to make space beneath its floor, and offset its
            # worldgen Y so the existing room stays at its original elevation.
            b={(x,y+2,z):v for v in n['blocks'] if v is not j for x,y,z in [v['pos']]}
            n['size'][1]+=2
            for z in range(5):
                floor=z
                for x in range(7,12):
                    # A descending stair replaces the blocked interior seam.
                    wall=x in (7,11)
                    for y in range(0,max(7,floor+4)):
                        if y<floor: material=state('sandstone')
                        elif wall: material=state('cut_sandstone')
                        elif y==floor: material=state('smooth_sandstone_stairs',facing='south',half='bottom',shape='straight',waterlogged='false')
                        else: material=state('air')
                        b[x,y,z]={'state':material}
            # The connection face must be on the actual edge of the template.
            b[9,2,0]=j
            # The original approach now leads into the underground corridor.
            # A separate south doorway climbs to two levels of the hillside.
            # The upper lane meets the raised berm left by terrain adaptation.
            for x, start in ((8,10),(9,10),(10,12),(11,12)):
                for z in range(start,19):
                    floor=4+z-start
                    b[x,floor,z]={'state':state('cut_sandstone') if z==start else state('smooth_sandstone_stairs',facing='south',half='bottom',shape='straight',waterlogged='false')}
                    for y in range(floor+1, max(floor+4,16 if z>=15 else 0)):
                        b[x,y,z]={'state':state('air')}
            n['blocks']=list(b.values())
            for pos,v in b.items():v['pos']=list(pos)
        if name.startswith('corridor'):
            # Preserve the corridor shell and lower its far end five blocks.
            # Replace the floor with stairs along the descending section.
            n['size'][1]+=5
            b={}
            for v in n['blocks']:
                x,y,z=v['pos']
                lift=min(5,max(0,z-6))
                v['pos']=[x,y+lift,z];b[x,y+lift,z]=v
                if 7<=z<=11 and y==0 and 1<=x<=7:
                    v['state']=state('smooth_sandstone_stairs',facing='south',half='bottom',shape='straight',waterlogged='false')
            n['blocks']=list(b.values())
        if name.startswith('chamber'):
            b={tuple(v['pos']):v for v in n['blocks']}
            for x in range(9,12):
                for y in (1,2,3,4):
                    pos=(x,y,20)
                    if b.get(pos) in jigsaws:continue
                    b[pos]={'pos':list(pos),'state':state('air')}
            n['blocks']=list(b.values())
        bounds=n['size']
        assert len({tuple(v['pos']) for v in n['blocks']})==len(n['blocks'])
        assert all(all(0<=q<b for q,b in zip(v['pos'],bounds)) for v in n['blocks'])
        # Preserve compound types, loot tags, and all unchanged block states.
        edited[f]=write(n)
    # Paper cannot resolve the old Fabric landmark blocks in templates. Keep
    # each landmark intact with a decorative vanilla block in the same slot.
    for family, marker in [('sunroad_shrine','aurelian_shrine_marker'),('fallen_watchpost','aurelian_watchpost_marker')]:
        for variant in (1,2):
            f=f'data/forager/structure/aurelian/{family}_{variant}.nbt'
            n=read_nbt(zin.read(f))
            matches=[p for p in n['palette'] if p['Name']=='forager:'+marker]
            assert len(matches)==1
            matches[0]['Name']='minecraft:chiseled_sandstone'
            edited[f]=write(n)
    f='data/forager/worldgen/structure/aurelian_burial_vault.json'
    definition=json.loads(zin.read(f));assert definition['start_height']=={'absolute':-7}
    definition['start_height']['absolute']=-9
    edited[f]=(json.dumps(definition,indent=2,sort_keys=True)+'\n').encode()
    f='pack.mcmeta'
    meta=json.loads(zin.read(f));meta['pack']['description']='FORAGER: The Lost Ages | Paper datapack 0.16.0-alpha.5'
    edited[f]=(json.dumps(meta,indent=2)+'\n').encode()
    with ZipFile(target,'w',ZIP_DEFLATED,compresslevel=9) as zout:
        for entry in zin.infolist():
            if not entry.is_dir():zout.writestr(ZipInfo(entry.filename),edited.get(entry.filename,zin.read(entry)),compress_type=ZIP_DEFLATED,compresslevel=9)
with ZipFile(target) as z: assert z.testzip() is None
