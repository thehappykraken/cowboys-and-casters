from io import BytesIO
from struct import unpack
import gzip, zlib
class NBT:
    def __init__(self, data): self.stream=BytesIO(data)
    def read(self,n):
        b=self.stream.read(n)
        if len(b)!=n:raise EOFError(n)
        return b
    def num(self,f):return unpack('>'+f,self.read({'b':1,'B':1,'h':2,'H':2,'i':4,'q':8,'f':4,'d':8}[f]))[0]
    def s(self):return self.read(self.num('H')).decode('utf-8',errors='replace')
    def value(self,t):
        if 1<=t<=6:return self.num(('b','h','i','q','f','d')[t-1])
        if t==7:return self.read(self.num('i'))
        if t==8:return self.s()
        if t==9:
            child,n=self.num('B'),self.num('i')
            return [self.value(child) for _ in range(n)]
        if t==10:
            res={}
            while (tag:=self.num('B')):
                name=self.s()
                res[name]=self.value(tag)
            return res
        if t in (11,12):
            n=self.num('i')
            return unpack(f'>{n}'+('i' if t==11 else 'q'),self.read(n*(4 if t==11 else 8)))
        raise ValueError(t)
    def root(self):
        t=self.num('B')
        if t!=10:raise ValueError(t)
        self.s()
        return self.value(t)
def read_nbt(data):
    return NBT(gzip.decompress(data) if data.startswith(b'\x1f\x8b') else data).root()
def read_chunk(region,cx,cz):
    fn=region/f'r.{cx//32}.{cz//32}.mca'
    if not fn.exists():return None
    with fn.open('rb') as stream:
        stream.seek(4*((cx&31)+32*(cz&31)))
        off=int.from_bytes(stream.read(3),'big')*4096
        if not off:return None
        stream.seek(off)
        n=unpack('>I',stream.read(4))[0]
        mode=stream.read(1)[0]
        data=stream.read(n-1)
    if mode&128:
        data=(region/f'c.{cx}.{cz}.mcc').read_bytes()
        mode&=127
    if mode==2:data=zlib.decompress(data)
    elif mode==1:data=gzip.decompress(data)
    elif mode!=3:raise ValueError(mode)
    return NBT(data).root()
def at(chunk,x,y,z):
    section=next((s for s in chunk['sections'] if s['Y']==y//16),None)
    if not section or not (bs:=section.get('block_states')):return 'minecraft:air'
    pal=bs['palette']
    if len(pal)==1:return pal[0]['Name']
    idx=(y&15)*256+(z&15)*16+(x&15)
    bits=max(4,(len(pal)-1).bit_length())
    values=64//bits
    offset=idx%values*bits
    data=bs['data']
    return pal[(data[idx//values]>>offset)&((1<<bits)-1)]['Name']

def write_template(template):
    """Serialize structure NBT with the vanilla tag types used by our templates."""
    from struct import pack
    out=BytesIO()
    def raw(f,*v):out.write(pack('>'+f,*v))
    def string(v):
        b=v.encode();raw('H',len(b));out.write(b)
    def typ(k,v):
        if isinstance(v,str):return 8
        if isinstance(v,int):return 3
        if isinstance(v,dict):return 10
        if isinstance(v,list):return 9
        raise TypeError((k,v))
    def write(t,v):
        if t==3:raw('i',v)
        elif t==8:string(v)
        elif t==9:
            child=typ('',v[0]) if v else 0
            raw('Bi',child,len(v))
            for i in v:write(child,i)
        elif t==10:
            for k,i in v.items():
                inner=typ(k,i);raw('B',inner);string(k);write(inner,i)
            raw('B',0)
        else:raise TypeError(t)
    raw('B',10);string('');write(10,template)
    return gzip.compress(out.getvalue(),mtime=0)
