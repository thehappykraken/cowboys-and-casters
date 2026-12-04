from pathlib import Path
import json,copy
ROOT=Path(__file__).resolve().parents[1]
a=ROOT/'src/main/resources/resource-pack/assets/forager'
def entity_model(source,out,height):
 d=json.loads((a/f'models/visual/{source}.json').read_text());elements=[]
 for part in d['parts'].values():
  pivot=part.get('pivot',[0,0,0])
  for e in part['elements']:
   v=copy.deepcopy(e);lo=[e['from'][i]+pivot[i] for i in range(3)];hi=[e['to'][i]+pivot[i] for i in range(3)]
   v['from']=[lo[0]+8,8-hi[1],lo[2]+8];v['to']=[hi[0]+8,8-lo[1],hi[2]+8];v.pop('rotation',None);elements.append(v)
 miny=min(e['from'][1] for e in elements);maxy=max(e['to'][1] for e in elements)
 scale=height*16/(maxy-miny)
 for e in elements:
  for key in ['from','to']:
   v=e[key];e[key]=[round(8+(v[0]-8)*scale,5),round(8+(v[1]-miny)*scale,5),round(8+(v[2]-8)*scale,5)]
 (a/f'models/item/{out}.json').write_text(json.dumps({'textures':{'atlas':d['texture'],'particle':'#atlas'},'elements':elements,'display':{'fixed':{'rotation':[0,180,0],'translation':[0,0,0],'scale':[1,1,1]}}},indent=2)+'\n')
for id in ['orin','mine_foreman','blacksmith','arcanist','spellweaver','stable_keeper']:entity_model('npc_'+id,'npc_'+id,1.5)
entity_model('breach_sentinel','sentinel_entity',1.5)
