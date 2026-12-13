from PIL import Image, ImageDraw, ImageFont
import math
S=2
W,H=480*S,640*S
img=Image.new('RGB',(W,H),(52,52,62)); d=ImageDraw.Draw(img)
horizon=H*0.30; groundY=H*0.82; laneNear=W*0.30; ph=H*0.22; cx=W/2
sOf=lambda z:1/(1+z); yOf=lambda s:horizon+(groundY-horizon)*s
wallPos=37.35
for y in range(int(horizon)):
    t=y/horizon; d.line([(0,y),(W,y)],fill=(int(40+215*t),int(20+130*t),90))
d.ellipse([cx-W*.13,horizon-W*.13,cx+W*.13,horizon+W*.13],fill=(255,205,130))
d.rectangle([0,horizon,W,H],fill=(52,52,62))
nb=14;bw=W/nb
for i in range(nb):
    bh=horizon*(.10+.22*(((i*7+3)%5)/4)); d.rectangle([i*bw,horizon-bh,(i+1)*bw-2,horizon],fill=(48,32,84))
d.rectangle([0,horizon,W,H],fill=(52,52,62))
sN=1.45
d.polygon([(cx,yOf(0)),(cx+1.5*laneNear*sN,yOf(sN)),(cx-1.5*laneNear*sN,yOf(sN))],fill=(96,88,84))
tf=wallPos%0.5
for k in range(18):
    z0=k*.5-tf; z1=z0+.14
    if z1<-.3: continue
    z0=max(z0,-.3); s0,s1=sOf(z0),sOf(z1)
    d.polygon([(cx-1.5*laneNear*s0,yOf(s0)),(cx+1.5*laneNear*s0,yOf(s0)),(cx+1.5*laneNear*s1,yOf(s1)),(cx-1.5*laneNear*s1,yOf(s1))],fill=(62,44,36))
for l in range(3):
    for sd in(-1,1):
        off=(l-1)+sd*.17
        d.line([(cx,yOf(0)),(cx+off*laneNear*sN,yOf(sN))],fill=(175,175,182),width=max(2,int(W*.006)))
ov=Image.new('RGBA',(W,H),(0,0,0,0)); od=ImageDraw.Draw(ov)
cols=[(40,110,130),(150,70,60),(90,60,130)]
def wq(side,z0,z1,v0,v1,col,dr=d):
    wx=1.85*laneNear; wh=H*.6; sa,sb=sOf(z0),sOf(z1)
    pts=[(cx+side*wx*sa,yOf(sa)-wh*sa*v0),(cx+side*wx*sb,yOf(sb)-wh*sb*v0),(cx+side*wx*sb,yOf(sb)-wh*sb*v1),(cx+side*wx*sa,yOf(sa)-wh*sa*v1)]
    dr.polygon(pts,fill=col)
frac=wallPos%1; base=int(wallPos)
for k in range(9,-1,-1):
    z0=k-frac; z1=z0+1
    if z1<-.3: continue
    z0=max(z0,-.3)
    for side in(-1,1):
        wq(side,z0,z1,0,1,cols[(base+k)%3]+(255,),od)
        zi0=z0+(z1-z0)*.15; zi1=z0+(z1-z0)*.85
        wq(side,zi0,zi1,.40,.78,(255,255,255,90),od)
        wq(side,z0,z1,0,.10,(0,0,0,90),od)
img.paste(ov,(0,0),ov); d=ImageDraw.Draw(img)
gf=wallPos%4
for k in range(3):
    z=k*4-gf
    if z<-.2: continue
    s=sOf(z); xl=cx-1.7*laneNear*s; xr=cx+1.7*laneNear*s; top=yOf(s)-2.4*ph*s; w=max(2,int(.06*ph*s))
    d.line([(xl,yOf(s)),(xl,top)],fill=(70,75,85),width=w); d.line([(xr,yOf(s)),(xr,top)],fill=(70,75,85),width=w); d.line([(xl,top),(xr,top)],fill=(70,75,85),width=w)
    r=max(2,.07*ph*s); d.ellipse([cx-r,top+.05*ph*s-r,cx+r,top+.05*ph*s+r],fill=(255,230,140))
def xOf(l,s): return cx+(l-1)*laneNear*s
def obj(t,lane,z):
    s=sOf(z); by=yOf(s); xc=xOf(lane,s); w=laneNear*.78*s; h=ph*s
    if t=='barrier':
        bh=.35*h; d.rectangle([xc-w/2,by-bh,xc+w/2,by],fill=(200,40,40)); sw=w/6
        for k in(0,2,4): d.rectangle([xc-w/2+k*sw,by-bh,xc-w/2+(k+1)*sw,by],fill=(255,255,255))
    elif t=='beam':
        pw=max(2,w*.08)
        d.rectangle([xc-w/2,by-1.3*h,xc-w/2+pw,by],fill=(90,90,90)); d.rectangle([xc+w/2-pw,by-1.3*h,xc+w/2,by],fill=(90,90,90))
        d.rectangle([xc-w/2,by-1.3*h,xc+w/2,by-.72*h],fill=(240,190,30)); sw=w/8
        for k in(0,2,4,6): d.rectangle([xc-w/2+k*sw,by-1.3*h,xc-w/2+(k+1)*sw,by-.72*h],fill=(40,40,40))
    elif t=='block':
        bh=1.45*h; tc=[(200,70,50),(40,120,170),(230,170,40)]
        d.rectangle([xc-w/2,by-bh,xc+w/2,by],fill=tc[lane%3])
        d.rectangle([xc-w/2,by-bh,xc+w/2,by-bh+.10*h],fill=(225,225,230))
        d.rectangle([xc-w*.42,by-bh*.80,xc+w*.42,by-bh*.52],fill=(30,40,60))
        d.rectangle([xc-w/2,by-.10*bh,xc+w/2,by],fill=tuple(int(c*.65) for c in tc[lane%3]))
        lr=max(2,.07*w)
        for sx in(-1,1): d.ellipse([xc+sx*w*.28-lr,by-bh*.24-lr,xc+sx*w*.28+lr,by-bh*.24+lr],fill=(255,240,170))
    else:
        r=max(2,.11*h); d.ellipse([xc-r*.7,by-.5*h-r,xc+r*.7,by-.5*h+r],fill=(255,210,40))
for t,l,z in [('block',2,3.6),('block',0,5.0),('coin',1,3.0),('coin',1,2.65),('coin',1,2.3),('coin',1,1.95),('barrier',0,2.4),('beam',2,1.3)]: obj(t,l,z)
def box(l,t,r,b,c): d.rectangle([l,t,r,b],fill=c)
def ninja(px,fy,t):
    u=ph; sw=math.sin(t); lL=max(0,sw)*.16*u; lR=max(0,-sw)*.16*u
    hip=fy-.40*u; lw=.15*u; purple=(85,35,120); dark=(60,25,85); gray=(62,66,68)
    for side in(-1,1):
        xc=px+side*.12*u; lift=lL if side<0 else lR
        box(xc-lw/2,hip,xc+lw/2,fy-lift,dark); box(xc-lw/2-.01*u,fy-lift-.10*u,xc+lw/2+.01*u,fy-lift,gray)
    sh=hip-.30*u
    for side in(-1,1):
        xc=px+side*.30*u; o=(-sw if side<0 else sw)*.08*u
        box(xc-.055*u,sh+o,xc+.055*u,sh+.28*u+o,purple); box(xc-.065*u,sh+.20*u+o,xc+.065*u,sh+.30*u+o,gray)
    d.rounded_rectangle([px-.23*u,hip-.34*u,px+.23*u,hip+.02*u],radius=.06*u,fill=purple)
    box(px-.17*u,hip-.30*u,px+.17*u,hip-.05*u,gray); box(px-.23*u,hip-.05*u,px+.23*u,hip,(30,30,35))
    box(px-.17*u,hip-.30*u,px-.10*u,hip-.05*u,(88,94,96))
    wd=max(2,int(.035*u))
    d.line([(px-.14*u,hip-.02*u),(px+.20*u,hip-.50*u)],fill=(150,150,158),width=wd)
    d.line([(px+.15*u,hip-.43*u),(px+.22*u,hip-.53*u)],fill=(40,30,30),width=wd)
    hy=hip-.34*u-.10*u
    d.ellipse([px-.17*u,hy-.17*u,px+.17*u,hy+.17*u],fill=(95,35,130))
    box(px-.17*u,hy-.04*u,px+.17*u,hy+.04*u,(55,30,95))
    w2=max(2,int(.05*u))
    d.line([(px+.02*u,hy+.02*u),(px+.12*u,hy+.22*u)],fill=(55,30,95),width=w2); d.line([(px+.02*u,hy+.02*u),(px-.08*u,hy+.20*u)],fill=(55,30,95),width=w2)
sh=Image.new('RGBA',(W,H),(0,0,0,0)); ImageDraw.Draw(sh).ellipse([cx-.35*ph,groundY-.04*ph,cx+.35*ph,groundY+.04*ph],fill=(0,0,0,90))
img.paste(sh,(0,0),sh); d=ImageDraw.Draw(img)
ninja(cx,groundY,0.9)
f=ImageFont.truetype('/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf',int(H*.04))
d.text((W*.04,H*.02),"1240",font=f,fill='white'); d.text((W*.96,H*.02),"\u25CF 17",font=f,fill='white',anchor='ra')
img.resize((W//S,H//S),Image.LANCZOS).save('/mnt/user-data/outputs/preview.png')