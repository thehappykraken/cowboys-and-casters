"""Validate cross-file deployment content in a FORAGER release directory."""
from pathlib import Path, PurePosixPath
from zipfile import ZipFile
from collections import Counter
from struct import unpack_from
from zlib import crc32
import hashlib,json,re,sys
from nbt import read_nbt
root=Path(sys.argv[1]) if len(sys.argv)>1 else Path(__file__).resolve().parents[1]
version='0.16.0-alpha.5'
def named(what,suffix):return root/f'forager-{what}-{version}.{suffix}'
def check(ok,msg):
    if not ok:errors.append(msg)
errors=[]
stats=Counter()
def as_dict(pairs):
    d={}
    for k,v in pairs:
        if k in d:raise ValueError(f'Duplicate JSON key {k}')
        d[k]=v
    return d
def doc(z,n):
    try:return json.loads(z.read(n),object_pairs_hook=as_dict)
    except Exception as e:errors.append(f'{n}: {e}');return {}
def png_valid(data):
    if data[:8]!=b'\x89PNG\r\n\x1a\n':return False
    i=8
    while i+12<=len(data):
        n=unpack_from('>I',data,i)[0];i+=4
        typ=data[i:i+4];body=data[i:i+4+n];i+=4+n
        if i+4>len(data) or crc32(body)!=unpack_from('>I',data,i)[0]:return False
        i+=4
        if typ==b'IEND':return n==0 and i==len(data)
    return False
def walk(d):
    if isinstance(d,dict):
        for k,v in d.items():
            yield k,v
            yield from walk(v)
    elif isinstance(d,list):
        for v in d:yield from walk(v)
def source_ref(s,registry,ext,assets):
    namespace,name=s.split(':',1)
    return f'{assets}/{namespace}/{registry}/{name}.{ext}'
def ref(ref_id,registry,ext,entries,origin,assets='assets'):
    if isinstance(ref_id,str) and ref_id.startswith('forager:'):
        p=source_ref(ref_id,registry,ext,assets)
        check(p in entries,f'{origin}: missing {p}')
        stats['cross_references']+=1

paths=(named('paper','jar'),named('resource-pack','zip'),named('datapack','zip'))
with ZipFile(paths[0]) as j,ZipFile(paths[1]) as r,ZipFile(paths[2]) as d:
    names=[set(z.namelist()) for z in (j,r,d)]
    for z,entries in zip((j,r,d),names):
        check(z.testzip() is None,f'Invalid CRC in {z.filename}')
        check(len(entries)==len(z.namelist()),f'Duplicate ZIP entries in {z.filename}')
        for f in entries:
            p=PurePosixPath(f)
            check(not p.is_absolute() and '..' not in p.parts and '\\' not in f,f'Unsafe ZIP path {f}')
            if f.endswith('.png'):
                check(png_valid(z.read(f)),f'Invalid PNG {f}');stats['png_files']+=1
            if f.endswith('.ogg'):
                check(z.read(f).startswith(b'OggS'),f'Invalid Ogg {f}');stats['ogg_files']+=1
    jnames,rnames,dnames=names
    jr={n:doc(j,n) for n in sorted(jnames) if n.endswith('.json')}
    rd={n:doc(r,n) for n in sorted(rnames) if n.endswith('.json')}
    dd={n:doc(d,n) for n in sorted(dnames) if n.endswith('.json')}
    stats['json_documents']=len(jr)+len(rd)+len(dd)+2
    check(doc(r,'pack.mcmeta')['pack']['min_format']==88,'Unexpected resource pack version')
    check(doc(d,'pack.mcmeta')['pack']['min_format']==[107,1],'Unexpected datapack version')
    check(f"version: '{version}'" in j.read('plugin.yml').decode(),'Wrong Paper plugin version')
    check('sentinel-health: 1024.0' in j.read('config.yml').decode(),'Stale default boss health')
    check('com/skyborn/forager/paper/ForagerPaperPlugin.class' in jnames and 'fabric.mod.json' not in jnames,'Invalid Paper entry point')
    indexed=[s.strip() for s in j.read('paper-item-index.txt').decode().splitlines() if s.strip() and not s.startswith('#')]
    check(len(indexed)==len(set(indexed)),'Duplicate indexed item')
    for s in indexed:
        ref('forager:'+s,'items','json',rnames,'item index')
    stats['indexed_items']=len(indexed)
    for n,o in rd.items():
        if '/items/' in n or '/blockstates/' in n:
            for k,v in walk(o):
                if k=='model':ref(v,'models','json',rnames,n)
        if '/models/' in n:
            ref(o.get('parent'),'models','json',rnames,n)
            for tex in o.get('textures',{}).values():ref(tex,'textures','png',rnames,n)
            for e in o.get('elements',[]):
                check(all(-16<=lo<=hi<=32 for lo,hi in zip(e['from'],e['to'])),f'Model bounds: {n}')
                stats['model_cuboids']+=1
        if '/font/' in n:
            for k,v in walk(o):
                if k=='file' and isinstance(v,str) and v.startswith('forager:') and v.endswith('.png'):
                    ref(v[:-4],'textures','png',rnames,n)
        if n.endswith('/sounds.json'):
            for event in o.values():
                for entry in event.get('sounds',[]):
                    if isinstance(entry,dict) and entry.get('type')=='event':continue
                    ref(entry if isinstance(entry,str) else entry.get('name'),'sounds','ogg',rnames,n)
    for n,o in dd.items():
        if '/worldgen/structure/' in n:ref(o.get('start_pool'),'worldgen/template_pool','json',dnames,n,'data')
        if '/worldgen/template_pool/' in n:
            ref(o.get('fallback'),'worldgen/template_pool','json',dnames,n,'data')
            for entry in o.get('elements',[]):
                e=entry['element']
                ref(e.get('location'),'structure','nbt',dnames,n,'data')
                ref(e.get('processors'),'worldgen/processor_list','json',dnames,n,'data')
        if '/worldgen/structure_set/' in n:
            for s in o['structures']:ref(s['structure'],'worldgen/structure','json',dnames,n,'data')
        if '/tags/item/' in n:
            for item in o.get('values',[]):
                val=item if isinstance(item,str) else item.get('id')
                check(not val.startswith('forager:'),f'{n}: non-registry custom item {val}')
    for n in sorted(f for f in dnames if f.endswith('.nbt')):
        t=read_nbt(d.read(n));stats['nbt_templates']+=1
        check(all(x['Name'].startswith('minecraft:') for x in t['palette']),f'{n}: custom block not converted to vanilla')
        check(len({tuple(b['pos']) for b in t['blocks']})==len(t['blocks']),f'{n}: duplicate positions')
        for b in t['blocks']:
            check(0<=b['state']<len(t['palette']) and all(0<=x<hi for x,hi in zip(b['pos'],t['size'])),f'{n}: malformed block entry')
            nbt=b.get('nbt',{})
            ref(nbt.get('LootTable'),'loot_table','json',dnames,n,'data')
            ref(nbt.get('pool'),'worldgen/template_pool','json',dnames,n,'data')
    stats['registry_structures']=sum(n.startswith('data/forager/worldgen/structure/') for n in dd)
sha1=hashlib.sha1(paths[1].read_bytes()).hexdigest()
if (root/'RESOURCE_PACK_SHA1.txt').exists():
    check((root/'RESOURCE_PACK_SHA1.txt').read_text().split()==[sha1,paths[1].name],'Incorrect advertised resource-pack SHA-1')
if (root/'SHA256SUMS.txt').exists():
    expected={n:s for s,n in (row.split() for row in (root/'SHA256SUMS.txt').read_text().splitlines())}
    for f in paths:check(expected.get(f.name)==hashlib.sha256(f.read_bytes()).hexdigest(),f'Stale checksum for {f.name}')
if (root/'config.example.yml').exists():
    check(f"sha1: '{sha1}'" in (root/'config.example.yml').read_text(),'Incorrect config example SHA-1')
if errors:
    print('\n'.join(errors),file=sys.stderr);sys.exit(1)
print(json.dumps(dict(stats),indent=2))
