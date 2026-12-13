import numpy as np, glob, os
from PIL import Image
from scipy import ndimage as ndi
U='/mnt/user-data/uploads/'
def f(p): return glob.glob(U+p+'*')[0]
A='/home/claude/p/NinjaRunner/app/src/main/assets/'

def key(img, strict=55, loose=85):
    a=np.asarray(img.convert('RGB')).astype(np.float32)
    bg=np.median(np.concatenate([a[:6,:6].reshape(-1,3),a[:6,-6:].reshape(-1,3)]),axis=0)
    d=np.sqrt(((a-bg)**2).sum(2))
    m=d<strict
    lab,n=ndi.label(d<loose)
    edge=set(np.unique(np.concatenate([lab[0],lab[-1],lab[:,0],lab[:,-1]])))-{0}
    m|=np.isin(lab,list(edge))
    zone=ndi.binary_dilation(m,iterations=2)
    alpha=np.ones(d.shape,np.float32)
    soft=np.clip((d-35)/(loose-35),0,1)
    alpha[zone]=soft[zone]
    alpha[m & (d<strict)]=0
    # despill
    r,g,b=a[...,0],a[...,1],a[...,2]
    lim=np.maximum(r,b)+8
    g2=np.where(zone,np.minimum(g,lim),g)
    out=np.dstack([r,g2,b,alpha*255]).clip(0,255).astype(np.uint8)
    # remove tiny specks
    return Image.fromarray(out,'RGBA')

def trim(im,pad=2):
    bb=im.getchannel('A').point(lambda v:255 if v>20 else 0).getbbox()
    im=im.crop(bb)
    return im

def square(im,sz):
    w,h=im.size;s=max(w,h);c=Image.new('RGBA',(s,s),(0,0,0,0));c.paste(im,((s-w)//2,(s-h)//2))
    return c.resize((sz,sz),Image.LANCZOS)

# --- powerups
pw=Image.open(f('9346d5a8'))
boxes=[(20,20,500,500),(522,20,1004,500),(20,522,500,1004),(522,522,1004,1004)]
for i,b in enumerate(boxes):
    im=trim(key(pw.crop(b)))
    square(im,160).save(A+'ui/pow_%d.png'%i)
# --- trains
for n,p in (('train.png','7c401fd5'),('wagon.png','6b61ad71')):
    im=trim(key(Image.open(f(p))))
    w=300;im=im.resize((w,round(im.height*w/im.width)),Image.LANCZOS);im.save(A+'ui/'+n);print(n,im.size)
# --- ninja
sh=key(Image.open(f('fdbf2e18')),strict=60,loose=90)
al=np.asarray(sh.getchannel('A'))>40
lab,n=ndi.label(ndi.binary_dilation(al,iterations=14))
objs=ndi.find_objects(lab)
fr=[]
for k,sl in enumerate(objs):
    sub=al[sl]&(lab[sl]==k+1)
    ys,xs=np.where(sub)
    y0,y1,x0,x1=ys.min()+sl[0].start,ys.max()+sl[0].start,xs.min()+sl[1].start,xs.max()+sl[1].start
    fr.append((y0,y1,x0,x1))
print(len(fr))
rows=[];fr.sort(key=lambda t:(t[0]+t[1])/2)
cur=[fr[0]]
for t in fr[1:]:
    if abs((t[0]+t[1])/2-np.mean([(q[0]+q[1])/2 for q in cur]))<95: cur.append(t)
    else: rows.append(cur);cur=[t]
rows.append(cur)
print([len(r) for r in rows])
seq=[]
for r in rows: seq+=sorted(r,key=lambda t:t[2])
crops=[sh.crop((x0-3,y0-3,x1+4,y1+4)) for (y0,y1,x0,x1) in seq]
hs=[c.height for c in crops[:7]];print('run h',hs, 'all',[c.size for c in crops])
REF=int(np.median(hs));print('REF',REF)
runS=list(range(7))+[0,1,2]
jumpS=[7,7,8,8,8,8,8,9,9,10]
slideS=[10,11,11,11,11,11,11,11,11,10]
deadS=[12,12,12,13,13,13,13,14,14,14]
for old in glob.glob(A+'ninja/*.png'): os.remove(old)
for nm,S in (('run',runS),('jump',jumpS),('slide',slideS),('dead',deadS)):
    for i,k in enumerate(S): crops[k].save(A+'ninja/%s_%d.png'%(nm,i))
open('/home/claude/ref.txt','w').write(str(REF))
# preview
pv=Image.new('RGBA',(15*110,200),(255,0,255,255))
for i,c in enumerate(crops):
    t=c.copy();t.thumbnail((105,190));pv.alpha_composite(t,(i*110,0)) if False else pv.paste(t,(i*110,0),t)
pv.save('/home/claude/ninja_prev.png')
# --- backgrounds
bgm=Image.open(f('758051d7')).convert('RGB')
bgm.save(A+'ui/bg_ready.jpg',quality=88);bgm.save(A+'ui/bg_over.jpg',quality=88)
sky=bgm.crop((0,0,572,548));full=Image.new('RGB',(1144,548));full.paste(sky,(0,0));full.paste(sky.transpose(Image.FLIP_LEFT_RIGHT),(572,0))
full=full.resize((round(1144*360/548),360),Image.LANCZOS);full.save(A+'ui/sky.jpg',quality=88)
# --- scenery
sc=Image.open(f('7b68a582')).convert('RGB')
a=np.asarray(sc).astype(np.float32)*np.array([0.55,0.68,0.92])
sc=Image.fromarray(a.clip(0,255).astype(np.uint8))
sc=sc.resize((253,512),Image.LANCZOS)
t=Image.new('RGB',(253,1024));t.paste(sc,(0,0));t.paste(sc.transpose(Image.FLIP_TOP_BOTTOM),(0,512))
t.save(A+'ui/side.jpg',quality=88)
# preview powers+trains
pv2=Image.new('RGBA',(160*4+300*2+20,330),(255,0,255,255))
for i in range(4):
    im=Image.open(A+'ui/pow_%d.png'%i);pv2.paste(im,(i*160,0),im)
x=640
for n in ('train.png','wagon.png'):
    im=Image.open(A+'ui/'+n);pv2.paste(im,(x,0),im);x+=310
pv2.save('/home/claude/pv2.png')