"""Generate original player-proportioned FORAGER NPC assets. Requires Pillow and NumPy.
Run from any directory; optional --preview PATH produces a lineup from the model geometry.
"""
from pathlib import Path
from PIL import Image, ImageDraw, ImageFont
import numpy as np, json, random, math, argparse
ROOT=Path(__file__).resolve().parents[1]
PACK=ROOT/'src/main/resources/resource-pack'
A=PACK/'assets/forager'
for d in [A/'models/item',A/'items',A/'textures/item/npc']:d.mkdir(parents=True,exist_ok=True)
ROLES = {
 'orin': dict(label='Orin',seed=101,skin=(183,127,85),hair=(101,67,42),vest=(87,105,67),coat=(106,119,75),shirt=(202,185,137),denim=(99,78,58),boot=(69,49,32),teal=(112,70,37),hat=(89,77,42),hatband=(53,49,32),headwear='explorer'),
 'mine_foreman': dict(label='Mine Foreman',seed=203,skin=(151,100,70),hair=(73,55,48),vest=(93,97,105),coat=(84,88,95),shirt=(146,121,84),denim=(70,78,88),boot=(64,49,43),teal=(164,121,53),hat=(132,115,75),hatband=(72,61,42),headwear='helmet'),
 'blacksmith': dict(label='Blacksmith',seed=309,skin=(145,86,55),hair=(48,35,31),vest=(73,49,38),coat=(84,52,35),shirt=(127,129,126),denim=(56,56,63),boot=(53,35,26),teal=(135,51,38),hat=(68,48,38),hatband=(47,34,27),headwear='none'),
 'arcanist': dict(label='Arcanist',seed=421,skin=(194,145,111),hair=(163,159,149),vest=(54,70,122),coat=(42,54,101),shirt=(98,113,165),denim=(48,52,80),boot=(40,34,55),teal=(170,127,62),hat=(52,63,114),hatband=(137,108,67),headwear='scholar'),
 'spellweaver': dict(label='Spellweaver',seed=537,skin=(162,115,88),hair=(78,48,87),vest=(103, 50,137),coat=(74,36,111),shirt=(128,79,157),denim=(64,37,83),boot=(51,31,65),teal=(188,145,78),hat=(86,39,119),hatband=(151,106,57),headwear='hood'),
 'stable_keeper': dict(label='Stable Keeper',seed=1885,headwear='western'),
}

def build(role):
 # Original character geometry: deliberately tailored western silhouette. Coordinates in authoring units.
 parts=[]
 def cub(name,lo,hi,mat):parts.append((name,lo,hi,mat))
 # Original player-shaped ranch character; full-length legs, straight arms and smaller square head.
 for side,x0,x1 in [('left',-4.15,-.18),('right',.18,4.15)]:
  cub(side+'_trouser',(x0,3.5,-2.15),(x1,12.1,2.15),'denim')
  cub(side+'_boot',(x0-.12,0,-2.85),(x1+.12,3.7,2.35),'boot')
 cub('torso',(-4.25,12.1,-2.6),(4.25,24.1,2.6),'vest')
 cub('belt',(-4.29,12.1,-2.68),(4.29,13.6,2.68),'belt')
 cub('buckle',(-.85,12.25,-2.96),(.85,13.45,-2.7),'brass')
 for side,x0,x1 in [('left',-7.9,-4.25),('right',4.25,7.9)]:
  cub(side+'_sleeve',(x0,17.0,-2.15),(x1,23.8,2.15),'shirt')
  cub(side+'_forearm',(x0+.08,13.8,-2.08),(x1-.08,17.1,2.08),'shirt')
  cub(side+'_cuff',(x0,13.55,-2.23),(x1,14.45,2.23),'cuff')
  cub(side+'_hand',(x0+.17,11.5,-1.95),(x1-.17,13.55,1.95),'skin')
 cub('bandana',(-3.4,23,-2.85),(3.4,24.25,2.55),'teal')
 cub('bandana_tip',(-1.45,21.4,-2.82),(1.45,23.0,-2.61),'teal')
 cub('head',(-4.15,24.25,-4.0),(4.15,32.45,4.0),'skin')
 cub('hair_back',(-4.2,28.7,3.96),(4.2,32.55,4.24),'hair')
 cub('hair_top',(-4.2,31.7,-4.05),(4.2,32.55,4.05),'hair')
 cub('brim',(-7.0,32.15,-5.9),(7.0,33.2,5.9),'hat')
 cub('brim_left',(-7,33.2,-5.45),(-5.45,33.65,5.45),'hat')
 cub('brim_right',(5.45,33.2,-5.45),(7,33.65,5.45),'hat')
 cub('crown',(-4.55,33.2,-4.15),(4.55,36.0,4.15),'hat')
 cub('crown_top',(-4.08,36,-3.65),(4.08,36.65,3.65),'hat')
 cub('hatband',(-4.66,33.25,-4.25),(4.66,34.15,4.25),'hatband')
 cub('hat_badge',(-.72,33.5,-4.44),(.72,34.17,-4.26),'brass')
 cub('pouch',(2.6,10.3,-3.32),(4.15,13.4,-2.15),'boot')
 cub('pouch_flap',(2.5,12.6,-3.46),(4.2,13.5,-2.13),'coat')
 cub('pouch_clasp',(3.06,12.15,-3.53),(3.6,12.8,-3.45),'brass')
 colors={'hair':(84,52,35),'denim':(58,65,69),'boot':(65,39,29),'coat':(119,75,43),'vest':(113,72,42),'belt':(55,34,25),'brass':(208,155,73),'shirt':(190,166,116),'cuff':(111,77,50),'skin':(169,110,72),'nose':(160,95,61),'teal':(49,112,105),'hat':(106,67,39),'hatband':(51,36,30)}

 profile=ROLES[role]
 rng=random.Random(profile['seed'])
 colors.update({k:v for k,v in profile.items() if k in colors})
 if role != 'stable_keeper':
  mode=profile['headwear']
  # Remove cowboy hat and utility pouch from other roles; use role-specific equipment.
  parts=[p for p in parts if p[0] not in {'brim','brim_left','brim_right','crown','crown_top','hatband','hat_badge','pouch','pouch_flap','pouch_clasp'}]
  if mode=='explorer':
   cub('brim',(-6.65,32.1,-5.45),(6.65,33,5.45),'hat');cub('crown',(-4.5,33,-4.15),(4.5,35.7,4.15),'hat');cub('hatband',(-4.62,33,-4.26),(4.62,34,4.26),'hatband')
   cub('satchel',(-5.45,12.6,2.15),(-1.75,19,4.2),'boot');cub('satchel_flap',(-5.55,17.7,2.05),(-1.65,19.15,4.35),'coat');cub('map_roll',(-3.9,18.95,2.5),(-2.1,23.1,4),'shirt')
   cub('strap',(-3.2,14.5,-2.86),(-2.3,23.05,-2.60),'boot');cub('compass',(-3.35,19.5,-3.1),(-2.15,20.7,-2.86),'brass')
  elif mode=='helmet':
   cub('helmet_shell',(-4.7,30.85,-4.35),(4.7,34.2,4.35),'hat');cub('helmet_ridge',(-3.2,34.2,-3.5),(3.2,35.1,3.5),'hat');cub('brim',(-5,30.6,-5.65),(5,31.6,4.55),'hatband')
   cub('lamp_housing',(-1.7,31.8,-5.35),(1.7,34.05,-4.32),'boot');cub('lamp',(-1.13,32.2,-5.65),(1.13,33.7,-5.35),'brass')
   for x in [-3.15,2.2]:cub('overall_strap',(x,15.2,-2.84),(x+.92,23.6,-2.61),'denim')
   cub('tool_pocket',(-2.5,13.7,-3.02),(2.5,17.3,-2.7),'denim')
  elif mode=='none':
   cub('apron',(-3.95,6.7,-3.02),(3.95,21.7,-2.59),'coat');cub('apron_strap',(-1.7,21.7,-2.8),(1.7,24.0,-2.6),'boot');cub('apron_pocket',(-2.8,10.7,-3.35),(2.8,14.6,-3.02),'vest')
   for x0,x1 in [(-7.95,-4.2),(4.2,7.95)]:cub('gauntlet',(x0,11.45,-2.23),(x1,15.1,2.23),'boot')
   cub('hammer_head',(-4.1,13,-3.9),(-1.45,14.6,-3.15),'denim');cub('hammer_handle',(-3.1,9.25,-3.7),(-2.42,13.1,-3.15),'boot')
  elif mode=='scholar':
   cub('cap_band',(-4.48,31.7,-4.35),(4.48,33.15,4.35),'hatband');cub('scholar_cap',(-4.65,33.15,-4.5),(4.65,34.85,4.5),'hat');cub('cap_top',(-3.6,34.85,-3.5),(3.6,35.7,3.5),'hat')
   cub('cap_symbol',(-.8,33.5,-4.7),(.8,34.4,-4.49),'brass')
   cub('robe_skirt',(-4.48,5.6,-2.8),(4.48,12.4,2.8),'coat');cub('stole_left',(-3.25,9.5,-3.03),(-2.05,23.5,-2.61),'brass');cub('stole_right',(2.05,9.5,-3.03),(3.25,23.5,-2.61),'brass')
   cub('book',(-2.9,13.5,-3.4),(.5,18.35,-2.9),'hatband');cub('book_spine',(-3.1,13.5,-3.52),(-2.7,18.35,-2.9),'brass')
  elif mode=='hood':
   cub('hood_top',(-4.65,31.8,-4.25),(4.65,34.7,4.55),'hat');cub('hood_back',(-4.65,24.8,3.9),(4.65,32.0,4.65),'hat')
   cub('hood_left',(-4.72,25.1,-4.45),(-3.95,32.0,4.55),'hat');cub('hood_right',(3.95,25.1,-4.45),(4.72,32,4.55),'hat')
   cub('hood_trim',(-4.65,31.6,-4.52),(4.65,32.25,-4.25),'brass');cub('hood_brooch',(-.85,23.0,-3.08),(.85,24.05,-2.85),'brass')
   cub('robe_skirt',(-4.65,4.6,-2.85),(4.65,12.4,2.85),'coat');cub('robe_hem',(-4.69,4.6,-2.89),(4.69,5.35,2.89),'brass')
   cub('sash',(-1.7,9,-3.05),(1.7,21.5,-2.65),'hat');cub('sash_gem',(-.65,19.3,-3.24),(.65,20.6,-3.05),'brass')
 faces=['north','south','west','east','up','down']
 # Each face receives an independently painted pixel tile. Rectangles packed with bleed margins.
 atlas=Image.new('RGBA',(512,512),(0,0,0,0)); ax=2;ay=2;row=0;elements=[];render_faces=[]
 def tile(name,mat,face,w,h):
  base=colors[mat]; im=Image.new('RGB',(w,h)); pix=im.load()
  for y in range(h):
   for x in range(w):
    delta=rng.choice([-7,-4,0,0,3,5]);pix[x,y]=tuple(max(0,min(255,q+delta)) for q in base)
  d=ImageDraw.Draw(im)
  def rect(a,b,c,e,col):
   x0=round(a*w);y0=round(b*h);x1=max(x0,round(c*w)-1);y1=max(y0,round(e*h)-1);d.rectangle((x0,y0,x1,y1),fill=col)
  dark=tuple(max(0,q-27) for q in base); light=tuple(min(255,q+23) for q in base)
  if mat in ['coat','vest','shirt','boot','hat','belt','cuff','denim','hatband'] and h>=4:
   d.line((0,h-1,w-1,h-1),fill=dark);d.line((0,0,w-1,0),fill=light)
  if name=='head':
   if face=='north':
    rect(0,0,1,.16,colors['hair']);rect(0,.14,.13,.37,colors['hair']);rect(.87,.14,1,.37,colors['hair'])
    rect(.14,.31,.43,.39,colors['hair']);rect(.57,.31,.86,.39,colors['hair'])
    rect(.15,.40,.43,.53,(234,219,180));rect(.57,.40,.85,.53,(234,219,180))
    rect(.30,.40,.43,.53,(51,86,77));rect(.57,.40,.70,.53,(51,86,77))
    rect(.44,.53,.56,.66,tuple(max(0,c-24) for c in colors['skin']))
    if role not in ('spellweaver','mine_foreman'):
     rect(.13,.66,.25,.87,colors['hair']);rect(.75,.66,.87,.87,colors['hair']);rect(.20,.82,.80,1,colors['hair'])
    rect(.33,.75,.67,.83,(70,43,34));rect(.37,.84,.63,.91,colors['skin'])
    if role=='arcanist':
     rect(.08,.36,.13,.58,(165,126,63));rect(.87,.36,.92,.58,(165,126,63));rect(.43,.45,.57,.50,(165,126,63));rect(.08,.54,.43,.59,(165,126,63));rect(.57,.54,.92,.59,(165,126,63))
   elif face in ['east','west','south']:
    rect(0,0,1,.23,colors['hair']);rect(0,.17,.13,.57,colors['hair']);rect(.87,.17,1,.57,colors['hair'])
  if name=='torso' and face=='north':
   rect(.34,0,.66,1,colors['shirt']);rect(.46,0,.54,1,tuple(max(0,c-35) for c in colors['shirt']));rect(.10,.05,.28,.85,light);rect(.72,.05,.90,.85,light)
   for y in [.3,.5,.7,.9]:rect(.48,y,.56,y+.07,(219,170,81))
  if name=='torso' and face=='south':
   rect(.07,.12,.13,.94,light);rect(.87,.12,.93,.94,light);rect(.48,.15,.52,.97,dark)
  if name=='coat_skirt' and face=='north':
   rect(.47,0,.54,1,(74,46,31));rect(.08,.1,.14,.9,light);rect(.86,.1,.92,.9,light)
  if name=='coat_skirt' and face=='south':rect(.48,.06,.53,1,dark)
  if mat=='shirt' and h>=5:
   rect(0,.15,.09,.90,light);rect(.91,.20,1,.85,dark)
   if name.endswith('forearm'):rect(.08,.63,.9,.76,(159,133,87))
  if mat=='boot' and h>=4:rect(.08,.72,.92,.90,(93,59,38))
  if name=='brim' and face=='up':
   rect(.05,.05,.95,.10,light);rect(.05,.90,.95,.95,dark)
  if mat=='teal':rect(.08,.1,.92,.22,tuple(min(255,c+32) for c in base));rect(.35,.50,.65,.66,tuple(min(255,c+50) for c in base))
  if mat=='brass':rect(.12,.12,.88,.28,(244,200,111));rect(.28,.28,.72,.72,(136,94,44))
  return im

 def place(im):
  nonlocal ax,ay,row
  w,h=im.size
  if ax+w+2>=512:ax=2;ay+=row+4;row=0
  assert ay+h+2<512
  atlas.paste(im,(ax,ay)); # border same color to prevent atlas sampling seams
  atlas.paste(im.crop((0,0,1,h)),(ax-1,ay));atlas.paste(im.crop((w-1,0,w,h)),(ax+w,ay));atlas.paste(im.crop((0,0,w,1)),(ax,ay-1));atlas.paste(im.crop((0,h-1,w,h)),(ax,ay+h))
  uv=[round(v*16/512,6) for v in (ax,ay,ax+w,ay+h)];ax+=w+4;row=max(row,h)
  return uv
 height=max(p[2][1] for p in parts)
 scale=24/height
 for name,lo,hi,mat in parts:
  x,y,z=np.array(hi)-np.array(lo); dims={'north':(x,y),'south':(x,y),'east':(z,y),'west':(z,y),'up':(x,z),'down':(x,z)}
  el={'from':[round(8+v*scale,5) for v in lo],'to':[round(8+v*scale,5) for v in hi],'faces':{}}
  for f in faces:
   w,h=[max(3,round(v*2)) for v in dims[f]]; im=tile(name,mat,f,w,h);uv=place(im);el['faces'][f]={'uv':uv,'texture':'#outfit'};render_faces.append((name,lo,hi,f,im))
  elements.append(el)
 model={'textures':{'outfit':f'forager:item/npc/{role}_player','particle':'#outfit'},'elements':elements}
 (A/f'models/item/npc_{role}.json').write_text(json.dumps(model,indent=2)+'\n');atlas.save(A/f'textures/item/npc/{role}_player.png')
 (A/f'items/npc_{role}.json').write_text(json.dumps({'model':{'type':'minecraft:model','model':f'forager:item/npc_{role}'}},indent=2)+'\n')
 # Orthographic rendering of the very same cuboids and per-face texture pixels.
 # Faces list vertices in top-left, top-right, bottom-right, bottom-left order.
 def facegeo(lo,hi,f):
  x0,y0,z0=lo;x1,y1,z1=hi
  return np.array({'north':[(x1,y1,z0),(x0,y1,z0),(x0,y0,z0),(x1,y0,z0)],'south':[(x0,y1,z1),(x1,y1,z1),(x1,y0,z1),(x0,y0,z1)],'west':[(x0,y1,z0),(x0,y1,z1),(x0,y0,z1),(x0,y0,z0)],'east':[(x1,y1,z1),(x1,y1,z0),(x1,y0,z0),(x1,y0,z1)],'up':[(x0,y1,z0),(x1,y1,z0),(x1,y1,z1),(x0,y1,z1)],'down':[(x0,y0,z1),(x1,y0,z1),(x1,y0,z0),(x0,y0,z0)]}[f],float)
 normals={'north':(0,0,-1),'south':(0,0,1),'west':(-1,0,0),'east':(1,0,0),'up':(0,1,0),'down':(0,-1,0)}
 def render(canvas,cx,cy,yaw,elev,pixscale):
  # camera points toward the origin, ground horizontal, vertex z-test on depth.
  yaw,elev=map(math.radians,(yaw,elev)); cam=np.array([math.sin(yaw)*math.cos(elev),math.sin(elev),-math.cos(yaw)*math.cos(elev)]);right=np.array([-math.cos(yaw),0,-math.sin(yaw)]);up=np.cross(right,cam);up=-up if up[1]<0 else up
  zbuf=np.full((canvas.height,canvas.width),-np.inf);buf=np.asarray(canvas).copy()
  for name,lo,hi,f,im in render_faces:
   normal=np.array(normals[f]);dot=normal@cam
   if dot<=1e-6:continue
   v=facegeo(lo,hi,f);v[:,1]-=height/2
   xy=np.column_stack((cx+v@right*pixscale,cy-v@up*pixscale)); dep=v@cam
   origin=xy[0];a=xy[1]-origin;b=xy[3]-origin;mat=np.column_stack((a,b));inv=np.linalg.inv(mat)
   xmin=max(0,int(np.floor(xy[:,0].min())));xmax=min(canvas.width-1,int(np.ceil(xy[:,0].max())));ymin=max(0,int(np.floor(xy[:,1].min())));ymax=min(canvas.height-1,int(np.ceil(xy[:,1].max())))
   X,Y=np.meshgrid(np.arange(xmin,xmax+1)+.5,np.arange(ymin,ymax+1)+.5);uv=np.stack((X-origin[0],Y-origin[1]),axis=-1)@inv.T;u,vv=uv[...,0],uv[...,1];depth=dep[0]+u*(dep[1]-dep[0])+vv*(dep[3]-dep[0]);zz=zbuf[ymin:ymax+1,xmin:xmax+1];m=(u>=0)&(u<=1)&(vv>=0)&(vv<=1)&(depth>zz)
   src=np.array(im);ix=np.clip((u*im.width).astype(int),0,im.width-1);iy=np.clip((vv*im.height).astype(int),0,im.height-1);shade={'north':1,'south':.92,'east':.80,'west':.84,'up':1.12,'down':.65}[f];rgb=np.clip(src[iy,ix]*shade,0,255).astype('uint8');buf[ymin:ymax+1,xmin:xmax+1][m]=rgb[m];zz[m]=depth[m]
  return Image.fromarray(buf)

 if role=='stable_keeper':
  # Head pivot is center of the standard player head; the custom head layer scales by 0.625.
  hat_names={'brim','brim_left','brim_right','crown','crown_top','hatband','hat_badge'}
  hat_elements=[]
  for (name,lo,hi,mat),element in zip(parts,elements):
   if name not in hat_names:continue
   new={'from':[round(8+lo[0]/.625,5),round(8+(lo[1]-28.0)/.625,5),round(8+lo[2]/.625,5)],'to':[round(8+hi[0]/.625,5),round(8+(hi[1]-28.0)/.625,5),round(8+hi[2]/.625,5)],'faces':element['faces']}
   hat_elements.append(new)
  # Center and reduce high hat for inventory/hand view; worn model stays head-relative.
  worn={'textures':model['textures'],'elements':hat_elements,'display':{'head':{'rotation':[0,0,0],'translation':[0,0,0],'scale':[1,1,1]},'gui':{'rotation':[25,40,0],'translation':[0,-6,0],'scale':[.70,.70,.70]},'ground':{'translation':[0,-5,0],'scale':[.5,.5,.5]},'firstperson_righthand':{'rotation':[0,-45,0],'translation':[0,-3,0],'scale':[.45,.45,.45]},'firstperson_lefthand':{'rotation':[0,45,0],'translation':[0,-3,0],'scale':[.45,.45,.45]},'thirdperson_righthand':{'translation':[0,-2,0],'scale':[.32,.32,.32]},'thirdperson_lefthand':{'translation':[0,-2,0],'scale':[.32,.32,.32]}}}
  (A/'models/item/cowboy_hat.json').write_text(json.dumps(worn,indent=2)+'\n')
  (A/'items/cowboy_hat.json').write_text(json.dumps({'model':{'type':'minecraft:model','model':'forager:item/cowboy_hat'}},indent=2)+'\n')
 return render, height

def main():
 parser=argparse.ArgumentParser();parser.add_argument('--preview',type=Path);args=parser.parse_args()
 atlas_path=PACK/'assets/minecraft/atlases/items.json'; atlas=json.loads(atlas_path.read_text())
 atlas['sources']=[x for x in atlas['sources'] if not (x.get('resource') or '').startswith('forager:item/npc/')]
 canvas=Image.new('RGB',(1680,1080),(30,37,39)) if args.preview else None
 if canvas:
  d=ImageDraw.Draw(canvas);font='/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf';serif='/usr/share/fonts/truetype/dejavu/DejaVuSerif-Bold.ttf'
  d.text((44,30),'COWBOYS & CASTERS  /  ALPHA 11',font=ImageFont.truetype(font,24),fill=(199,160,96))
  d.text((43,65),'The frontier roster',font=ImageFont.truetype(serif,48),fill=(242,228,194))
  d.text((46,130),'SIX ORIGINAL CHARACTER MODELS  |  JAVA ITEM DISPLAYS',font=ImageFont.truetype(font,18),fill=(150,178,172))
 for i,role in enumerate(ROLES):
  render,height=build(role); atlas['sources'].append({'type':'minecraft:single','resource':f'forager:item/npc/{role}_player'})
  if canvas:
   cx=165+i*270;cy=550;sc=540/height
   d=ImageDraw.Draw(canvas);d.ellipse((cx-100,cy+height/2*sc-8,cx+100,cy+height/2*sc+20),fill=(21,27,28))
   canvas=render(canvas,cx,cy,21,8,sc);d=ImageDraw.Draw(canvas)
   d.text((cx,cy+height/2*sc+46),ROLES[role]['label'],font=ImageFont.truetype(font,21),anchor='mt',fill=(232,218,183))
 atlas_path.write_text(json.dumps(atlas,indent=2)+'\n')
 if canvas:
  d=ImageDraw.Draw(canvas);d.text((46,1035),'Offline render of the exported cuboids and texture atlas. In-game rendering requires client acceptance.',font=ImageFont.truetype(font,17),fill=(150,178,172));canvas.save(args.preview)
if __name__=='__main__':main()
