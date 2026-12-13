import struct
f=open('/mnt/user-data/uploads/1794414380096-bus.dat','rb')
d=f.read()
n=struct.unpack('>H',d[6:8])[0]
sec={}
for i in range(n):
    b=d[8+i*9:8+i*9+9]
    sec[b[0]]=struct.unpack('>ii',b[1:9])
print(n,sec)
def vint(b,p):
    r=0;s=0
    while True:
        c=b[p];p+=1
        r|=(c&127)<<s
        if not c&128: return r,p
        s+=7
def rstr(b,p):
    l,p=vint(b,p); return b[p:p+l].decode('utf8'),p+l
o,l=sec[1]; m=d[o:o+l]
fd,days=struct.unpack('>iH',m[:6]); p=6
ns,p=vint(m,p); p+=8*ns
na,p=vint(m,p); ag=[]
for i in range(na):
    s,p=rstr(m,p); ag.append(s)
built,p=rstr(m,p)
print(fd,days,ns,na,ag[:5],built)
o,l=sec[2]; m=d[o:o+12]; nst,p=vint(m,0); per,p=vint(m,p); print('stops',nst,per)
o,l=sec[3]; m=d[o:o+6]; nl,p=vint(m,0); print('lines',nl)
o,l=sec[4]; m=d[o:o+6]; npat,p=vint(m,0); print('pats',npat)