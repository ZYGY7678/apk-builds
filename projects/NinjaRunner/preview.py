from PIL import Image, ImageDraw, ImageFont
import math
S=2
W,H=480*S,640*S
img=Image.new('RGB',(W,H),(30,70,40))
d=ImageDraw.Draw(img)
horizon=H*0.30; groundY=H*0.82; laneNear=W*0.30; ph=H*0.22; cx=W/2
sOf=lambda z:1/(1+z)
yOf=lambda s:horizon+(groundY-horizon)*s
xOf=lambda l,s:cx+(l-1)*laneNear*s
# sky
for y in range(int(horizon)):
    t=y/horizon
    d.line([(0,y),(W,y)],fill=(int(40+215*t),int(20+130*t),int(90+0*t)))
# road
sN=1.45
d.polygon([(cx,yOf(0)),(cx,yOf(0)),(cx+1.5*laneNear*sN,yOf(sN)),(cx-1.5*laneNear*sN,yOf(sN))],fill=(70,70,80))
ov=Image.new('RGBA',(W,H),(0,0,0,0)); od=ImageDraw.Draw(ov)
off=0.3
for k in range(12):
    z0=k*0.8-off; z1=z0+0.4
    if z1<-0.3: continue
    z0=max(z0,-0.3); s0,s1=sOf(z0),sOf(z1)
    od.polygon([(cx-1.5*laneNear*s0,yOf(s0)),(cx+1.5*laneNear*s0,yOf(s0)),(cx+1.5*laneNear*s1,yOf(s1)),(cx-1.5*laneNear*s1,yOf(s1))],fill=(255,255,255,60))
img.paste(ov,(0,0),ov); d=ImageDraw.Draw(img)
for b in(-1,1):
    d.line([(cx,yOf(0)),(cx+b*0.5*laneNear*sN,yOf(sN))],fill=(235,235,235),width=int(W*0.008))
    d.line([(cx,yOf(0)),(cx+b*1.5*laneNear*sN,yOf(sN))],fill=(255,200,40),width=int(W*0.008))

def obj(t,lane,z):
    s=sOf(z); by=yOf(s); xc=xOf(lane,s); w=laneNear*0.78*s; h=ph*s
    if t=='barrier':
        bh=.35*h; d.rectangle([xc-w/2,by-bh,xc+w/2,by],fill=(200,40,40))
        sw=w/6
        for k in (0,2,4): d.rectangle([xc-w/2+k*sw,by-bh,xc-w/2+(k+1)*sw,by],fill=(255,255,255))
    elif t=='beam':
        pw=max(2,w*.08)
        d.rectangle([xc-w/2,by-1.3*h,xc-w/2+pw,by],fill=(90,90,90)); d.rectangle([xc+w/2-pw,by-1.3*h,xc+w/2,by],fill=(90,90,90))
        d.rectangle([xc-w/2,by-1.3*h,xc+w/2,by-.72*h],fill=(240,190,30))
        sw=w/8
        for k in (0,2,4,6): d.rectangle([xc-w/2+k*sw,by-1.3*h,xc-w/2+(k+1)*sw,by-.72*h],fill=(40,40,40))
    elif t=='block':
        bh=1.45*h; d.rectangle([xc-w/2,by-bh,xc+w/2,by],fill=(40,90,170))
        d.rectangle([xc-w/2,by-bh,xc+w/2,by-bh+.12*h],fill=(25,55,110))
        ww,wh=w*.26,bh*.22
        d.rectangle([xc-w*.36,by-bh*.78,xc-w*.36+ww,by-bh*.78+wh],fill=(255,235,150))
        d.rectangle([xc+w*.10,by-bh*.78,xc+w*.10+ww,by-bh*.78+wh],fill=(255,235,150))
    else:
        r=max(2,.11*h); d.ellipse([xc-r*.7,by-.5*h-r,xc+r*.7,by-.5*h+r],fill=(255,210,40))

def box(l,t,r,b,c): d.rectangle([l,t,r,b],fill=c)
def ninja(px,fy,t,air=False):
    u=ph; sw=math.sin(t)
    lL=.14*u if air else max(0,sw)*.16*u
    lR=.14*u if air else max(0,-sw)*.16*u
    hip=fy-.40*u; lw=.15*u
    purple=(85,35,120); dark=(60,25,85); gray=(62,66,68)
    for side in(-1,1):
        xc=px+side*.12*u; lift=lL if side<0 else lR
        box(xc-lw/2,hip,xc+lw/2,fy-lift,dark)
        box(xc-lw/2-.01*u,fy-lift-.10*u,xc+lw/2+.01*u,fy-lift,gray)
    sh=hip-.30*u
    swL=-.16*u if air else -sw*.08*u; swR=-.16*u if air else sw*.08*u
    for side in(-1,1):
        xc=px+side*.30*u; o=swL if side<0 else swR
        box(xc-.055*u,sh+o,xc+.055*u,sh+.28*u+o,purple)
        box(xc-.065*u,sh+.20*u+o,xc+.065*u,sh+.30*u+o,gray)
    d.rounded_rectangle([px-.23*u,hip-.34*u,px+.23*u,hip+.02*u],radius=.06*u,fill=purple)
    box(px-.17*u,hip-.30*u,px+.17*u,hip-.05*u,gray)
    box(px-.23*u,hip-.05*u,px+.23*u,hip,(30,30,35))
    hy=hip-.34*u-.10*u
    d.ellipse([px-.17*u,hy-.17*u,px+.17*u,hy+.17*u],fill=(95,35,130))
    box(px-.17*u,hy-.04*u,px+.17*u,hy+.04*u,(55,30,95))
    wd=max(2,int(.05*u))
    d.line([(px+.02*u,hy+.02*u),(px+.12*u,hy+.22*u)],fill=(55,30,95),width=wd)
    d.line([(px+.02*u,hy+.02*u),(px-.08*u,hy+.20*u)],fill=(55,30,95),width=wd)

# far to near
for t,l,z in [('block',2,3.6),('coin',1,3.0),('coin',1,2.65),('coin',1,2.3),('coin',1,1.95),('barrier',0,2.4),('beam',2,1.3)]:
    obj(t,l,z)
# shadow + player (lane 1)
px=cx
sh=Image.new('RGBA',(W,H),(0,0,0,0)); ImageDraw.Draw(sh).ellipse([px-.35*ph,groundY-.04*ph,px+.35*ph,groundY+.04*ph],fill=(0,0,0,90))
img.paste(sh,(0,0),sh); d=ImageDraw.Draw(img)
ninja(px,groundY,0.9)
# HUD
try: f=ImageFont.truetype('/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf',int(H*0.04))
except: f=ImageFont.load_default()
d.text((W*.04,H*.02),"1240",font=f,fill='white')
d.text((W*.96,H*.02),"\u25CF 17",font=f,fill='white',anchor='ra')
img=img.resize((W//S,H//S),Image.LANCZOS)
img.save('/mnt/user-data/outputs/preview.png')