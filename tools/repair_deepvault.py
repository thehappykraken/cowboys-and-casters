"""Reproduce the 0.16 Deepvault bridge and staircase correction (idempotent)."""
from pathlib import Path
import json,copy
from nbt_codec import Tag,read,write,plain
BASE=Path(__file__).resolve().parents[1]/'src/main/resources/datapack/data/forager'
struct=BASE/'structure/arcanum/deepvault'; pools=BASE/'worldgen/template_pool/arcanum/deepvault'
name,hub=read(struct/'hub.nbt');hp=plain(hub)
for block in hub.value['blocks'].value[1]:
    d=block.value
    if 'nbt' not in d or 'pool' not in d['nbt'].value:continue
    n=d['nbt'].value;pos=plain(d['pos'])
    if pos==[0,2,15]:
        n['pool']=Tag(8,'forager:arcanum/deepvault/final_bridges');n['target']=Tag(8,'forager:deepvault_final_bridge');n['selection_priority']=Tag(3,100);n['placement_priority']=Tag(3,100)
    elif pos in ([15,2,0],[30,2,15]):
        n['pool']=Tag(8,'forager:arcanum/deepvault/grand_bridges');n['target']=Tag(8,'forager:deepvault_grand_bridge');n['selection_priority']=Tag(3,20);n['placement_priority']=Tag(3,20)
write(struct/'hub.nbt',name,hub)
for kind in ('grand','final'):
    name,root=read(struct/'corridor_1.nbt')
    for block in root.value['blocks'].value[1]:
        d=block.value
        if 'nbt' not in d or 'pool' not in d['nbt'].value:continue
        n=d['nbt'].value;pos=plain(d['pos'])
        if pos==[5,2,22]:n['name']=Tag(8,f'forager:deepvault_{kind}_bridge')
        elif pos==[5,2,0]:
            n['pool']=Tag(8,f'forager:arcanum/deepvault/{kind}_chambers');n['target']=Tag(8,f'forager:deepvault_{kind}')
            n['selection_priority']=Tag(3,100 if kind=='final' else 20);n['placement_priority']=Tag(3,100 if kind=='final' else 20)
    write(struct/f'{kind}_bridge.nbt',name,root)
    pool={'name':f'forager:arcanum/deepvault/{kind}_bridges','fallback':'minecraft:empty','elements':[{'weight':1,'element':{'element_type':'minecraft:single_pool_element','location':f'forager:arcanum/deepvault/{kind}_bridge','processors':'minecraft:empty','projection':'rigid'}}]}
    (pools/f'{kind}_bridges.json').write_text(json.dumps(pool,indent=2)+'\n')
name,root=read(struct/'final_reliquary.nbt'); palette=root.value['palette'].value[1]
def state(blockname):
    for i,x in enumerate(palette):
        if x.value.get('Name',Tag(8,'')).value==blockname:return i
    palette.append(Tag(10,{'Name':Tag(8,blockname)}));return len(palette)-1
stone=state('minecraft:polished_deepslate');air=state('minecraft:air')
blocks=root.value['blocks'].value[1]; bypos={tuple(plain(x.value['pos'])):x for x in blocks}
def setblock(pos,index):
    block=bypos.get(pos)
    if block is None:
        block=Tag(10,{'pos':Tag(9,(3,[Tag(3,v) for v in pos])),'state':Tag(3,index)});blocks.append(block);bypos[pos]=block
    if palette[block.value['state'].value].value['Name'].value=='minecraft:jigsaw':return
    block.value['state']=Tag(3,index);block.value.pop('nbt',None)
# Entrance floor 0, seven full-block steps, upper walkway floor 8.
for z in range(17,39):
    floor=max(0,min(8,34-z))
    for x in range(18,21):
        for y in range(floor+1):setblock((x,y,z),stone)
        for y in (floor+1,floor+2):setblock((x,y,z),air)
write(struct/'final_reliquary.nbt',name,root)
# Mandatory routes must not lose supporting blocks to random decay.
pool=json.loads((pools/'final_chambers.json').read_text())
for element in pool['elements']:element['element']['processors']='minecraft:empty'
(pools/'final_chambers.json').write_text(json.dumps(pool,indent=2)+'\n')
print('Deepvault bridges and reliquary stairs repaired')
