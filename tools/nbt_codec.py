"""Small typed NBT codec used by structure verification and repair tools."""
from dataclasses import dataclass
import struct,gzip
@dataclass
class Tag:
    type:int
    value:object
class Reader:
    def __init__(self,data):self.data=data;self.offset=0
    def take(self,n):r=self.data[self.offset:self.offset+n];self.offset+=n;return r
    def number(self,f):return struct.unpack('>'+f,self.take(struct.calcsize('>'+f)))[0]
    def text(self):return self.take(self.number('H')).decode('utf-8')
    def payload(self,t):
        if t in range(1,7):v=self.number({1:'b',2:'h',3:'i',4:'q',5:'f',6:'d'}[t])
        elif t==7:v=self.take(self.number('i'))
        elif t==8:v=self.text()
        elif t==9:
            sub=self.number('B');n=self.number('i');v=(sub,[self.payload(sub) for _ in range(n)])
        elif t==10:
            v={}
            while True:
                sub=self.number('B')
                if not sub:break
                name=self.text();v[name]=self.payload(sub)
        elif t in (11,12):v=[self.number('i' if t==11 else 'q') for _ in range(self.number('i'))]
        else:raise ValueError(t)
        return Tag(t,v)
    def root(self):t=self.number('B');name=self.text();return name,self.payload(t)
def text(value):b=value.encode('utf8');return struct.pack('>H',len(b))+b
def payload(tag):
    t,v=tag.type,tag.value
    if t in range(1,7):return struct.pack('>'+{1:'b',2:'h',3:'i',4:'q',5:'f',6:'d'}[t],v)
    if t==7:return struct.pack('>i',len(v))+v
    if t==8:return text(v)
    if t==9:return bytes([v[0]])+struct.pack('>i',len(v[1]))+b''.join(payload(x) for x in v[1])
    if t==10:return b''.join(bytes([x.type])+text(k)+payload(x) for k,x in v.items())+b'\0'
    if t in (11,12):return struct.pack('>i',len(v))+b''.join(struct.pack('>i' if t==11 else '>q',x) for x in v)
    raise ValueError(t)
def read(path):return Reader(gzip.decompress(path.read_bytes())).root()
def write(path,name,root):path.write_bytes(gzip.compress(bytes([root.type])+text(name)+payload(root),mtime=0))
def plain(tag):
    if tag.type==10:return {k:plain(v) for k,v in tag.value.items()}
    if tag.type==9:return [plain(v) for v in tag.value[1]]
    return tag.value
