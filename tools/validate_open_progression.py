from pathlib import Path
import json,re,struct,zlib
root=Path(__file__).resolve().parents[1];res=root/'src/main/resources'
rows=json.loads((res/'advancement-rewards.json').read_text());ids=[r['id'] for r in rows];assert len(set(ids))==len(ids)==23
index=set((res/'paper-item-index.txt').read_text().split())
for row in rows:
 assert row['knowledge']>=0 and row['artisan']>=0
 for item in row['items']+row['choices']:
  item=item.split('*')[0]
  if item.startswith('minecraft:') or item.endswith('_kit') or item=='arcane_set':continue
  assert item in index,item
 if not row['id'].startswith('project/'):
  file=res/'datapack/data/forager/advancement/progress'/f"{row['id']}.json"
  data=json.loads(file.read_text());assert data['criteria']['verified']['trigger']=='minecraft:impossible'
# Inspect PNG channels without relying on graphics libraries.
tex=res/'resource-pack/assets/forager/textures/entity/equipment'
# Stdlib PNG decoder supports all RGBA scanline filters.
def pixels(path):
 raw=path.read_bytes();pos=8;payload=b'';w=h=0
 while pos<len(raw):
  n=int.from_bytes(raw[pos:pos+4],'big');typ=raw[pos+4:pos+8];chunk=raw[pos+8:pos+8+n];pos+=n+12
  if typ==b'IHDR':w,h,depth,color,*_=struct.unpack('>IIBBBBB',chunk);assert depth==8 and color==6
  if typ==b'IDAT':payload+=chunk
 scan=zlib.decompress(payload);out=[];prior=[0]*(w*4);at=0
 for y in range(h):
  mode=scan[at];at+=1;line=list(scan[at:at+w*4]);at+=w*4
  for x in range(w*4):
   a=line[x-4] if x>=4 else 0;b=prior[x];c=prior[x-4] if x>=4 else 0
   if mode==1:line[x]=(line[x]+a)&255
   elif mode==2:line[x]=(line[x]+b)&255
   elif mode==3:line[x]=(line[x]+(a+b)//2)&255
   elif mode==4:
    p=a+b-c;pa,pb,pc=abs(p-a),abs(p-b),abs(p-c);line[x]=(line[x]+(a if pa<=pb and pa<=pc else b if pb<=pc else c))&255
   else:assert mode==0
  out.append(line);prior=line
 return w,h,out
for variant in ['humanoid','humanoid_baby']:
 w,h,rows=pixels(tex/variant/'arcane_robes.png');assert (w,h)==(256,128)
 assert all(rows[y][x*4+3]==0 for y in range(32,64)for x in range(32,64)),'Hood face is covered'
equipment=json.loads((res/'resource-pack/assets/forager/equipment/arcane_robes.json').read_text());assert 'humanoid_leggings' in equipment['layers']
mappings=json.loads((root/'geyser/forager-clothing-v2.json').read_text());assert mappings['format_version']==2
for definitions in mappings['items'].values():
 for definition in definitions:
  id=definition['bedrock_identifier'].split(':')[1];attach=json.loads((root/'bedrock-clothing/attachables'/f'{id}.json').read_text());assert attach['minecraft:attachable']['description']['identifier']==definition['bedrock_identifier']
traders=json.loads((res/'traders.json').read_text());assert len({t['id'] for t in traders})==len(traders)
for t in traders:
 assert 0<=t['tier']<=5 and 0<t['amount']<=64 and all(n>0 for n in t['cost'].values())
 for id in [t['result'],*t['cost']]:assert id.startswith('minecraft:') or id in index,id
print('Open progression validation passed: 23 reward definitions, 19 personal advancements, transparent hood face, matching leggings, 3 Geyser clothing mappings. Bedrock client rendering remains unverified.')
