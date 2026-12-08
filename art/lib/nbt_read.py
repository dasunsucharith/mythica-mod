import struct, zlib, gzip, io, os
def _r(f, n): return f.read(n)
def read_tag(f, t):
    if t==1: return struct.unpack('>b',_r(f,1))[0]
    if t==2: return struct.unpack('>h',_r(f,2))[0]
    if t==3: return struct.unpack('>i',_r(f,4))[0]
    if t==4: return struct.unpack('>q',_r(f,8))[0]
    if t==5: return struct.unpack('>f',_r(f,4))[0]
    if t==6: return struct.unpack('>d',_r(f,8))[0]
    if t==7: n=struct.unpack('>i',_r(f,4))[0]; return _r(f,n)
    if t==8: n=struct.unpack('>H',_r(f,2))[0]; return _r(f,n).decode('utf8','replace')
    if t==9:
        et=_r(f,1)[0]; n=struct.unpack('>i',_r(f,4))[0]
        return [read_tag(f,et) for _ in range(n)]
    if t==10:
        d={}
        while True:
            tt=_r(f,1)[0]
            if tt==0: return d
            n=struct.unpack('>H',_r(f,2))[0]; name=_r(f,n).decode('utf8','replace')
            d[name]=read_tag(f,tt)
    if t==11: n=struct.unpack('>i',_r(f,4))[0]; return list(struct.unpack('>%di'%n,_r(f,4*n)))
    if t==12: n=struct.unpack('>i',_r(f,4))[0]; return list(struct.unpack('>%dq'%n,_r(f,8*n)))
    raise ValueError(t)
def read_root(data):
    f=io.BytesIO(data); t=f.read(1)[0]; n=struct.unpack('>H',f.read(2))[0]; f.read(n); return read_tag(f,t)
def chunks(path):
    with open(path,'rb') as fh: buf=fh.read()
    for i in range(1024):
        off=int.from_bytes(buf[i*4:i*4+3],'big'); cnt=buf[i*4+3]
        if off==0: continue
        o=off*4096; ln=struct.unpack('>i',buf[o:o+4])[0]; comp=buf[o+4]
        raw=buf[o+5:o+4+ln]
        if comp==2: raw=zlib.decompress(raw)
        elif comp==1: raw=gzip.decompress(raw)
        elif comp==3: pass
        else: continue
        yield i, read_root(raw)
