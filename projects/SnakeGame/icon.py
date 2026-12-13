from PIL import Image, ImageDraw
import math, os
S=1024
def lerp(a,b,t): return tuple(int(a[i]+(b[i]-a[i])*t) for i in range(3))
def bez(p0,p1,p2,p3,t):
    u=1-t
    return (u**3*p0[0]+3*u*u*t*p1[0]+3*u*t*t*p2[0]+t**3*p3[0],
            u**3*p0[1]+3*u*u*t*p1[1]+3*u*t*t*p2[1]+t**3*p3[1])
def art():
    im=Image.new("RGBA",(S,S),(0,0,0,0)); d=ImageDraw.Draw(im)
    ax,ay,ar=300,350,125
    red=(229,57,53,255)
    d.ellipse((ax-ar*1.0,ay-ar*0.75,ax+ar*0.45,ay+ar*0.75),fill=red)
    d.ellipse((ax-ar*0.45,ay-ar*0.75,ax+ar*1.0,ay+ar*0.75),fill=red)
    d.ellipse((ax-ar*0.8,ay-ar*0.2,ax+ar*0.8,ay+ar*1.0),fill=red)
    d.ellipse((ax-ar*0.72,ay-ar*0.45,ax-ar*0.42,ay-ar*0.12),fill=(255,205,210,255))
    d.line((ax,ay-ar*0.55,ax+14,ay-ar*1.2),fill=(109,76,65,255),width=18)
    d.ellipse((ax+14,ay-ar*1.45,ax+ar*0.75,ay-ar*0.98),fill=(156,204,101,255))
    P=[(250,860),(250,560),(780,760),(740,430)]
    n=140
    pts=[bez(*P,i/n) for i in range(n+1)]
    for i,(x,y) in enumerate(pts):
        t=i/n; r=52+30*t
        c=lerp((30,122,52),(118,255,3),t**0.8)
        d.ellipse((x-r,y-r,x+r,y+r),fill=c+(255,))
    hx,hy=pts[-1]; dx,dy=pts[-1][0]-pts[-6][0],pts[-1][1]-pts[-6][1]
    L=math.hypot(dx,dy); fx,fy=dx/L,dy/L; sx,sy=-fy,fx
    hr=104
    d.ellipse((hx-hr,hy-hr,hx+hr,hy+hr),fill=(139,255,58,255))
    for k in (-1,1):
        ex=hx+fx*hr*0.25+sx*k*hr*0.5; ey=hy+fy*hr*0.25+sy*k*hr*0.5
        d.ellipse((ex-38,ey-38,ex+38,ey+38),fill=(255,255,255,255))
        d.ellipse((ex+fx*12-18,ey+fy*12-18,ex+fx*12+18,ey+fy*12+18),fill=(17,17,17,255))
    tx0,ty0=hx+fx*hr*0.95,hy+fy*hr*0.95; tx1,ty1=hx+fx*hr*1.6,hy+fy*hr*1.6
    d.line((tx0,ty0,tx1,ty1),fill=(255,23,68,255),width=16)
    for k in (-1,1):
        d.line((tx1,ty1,tx1+fx*40+sx*k*34,ty1+fy*40+sy*k*34),fill=(255,23,68,255),width=14)
    return im
def background():
    bg=Image.new("RGBA",(S,S)); px=bg.load()
    for y in range(S):
        c=lerp((22,56,78),(9,20,30),y/S)
        for x in range(S): px[x,y]=c+(255,)
    d=ImageDraw.Draw(bg); g=S//8
    for i in range(0,S+1,g):
        d.line((i,0,i,S),fill=(255,255,255,14),width=3); d.line((0,i,S,i),fill=(255,255,255,14),width=3)
    m=Image.new("L",(S,S),0); ImageDraw.Draw(m).rounded_rectangle((0,0,S-1,S-1),radius=int(S*0.22),fill=255)
    bg.putalpha(m); return bg
a=art(); legacy=Image.alpha_composite(background(),a)
for name,sz in (("mdpi",48),("hdpi",72),("xhdpi",96),("xxhdpi",144),("xxxhdpi",192)):
    legacy.resize((sz,sz),Image.LANCZOS).save(f"res/mipmap-{name}/ic_launcher.png")
fg=Image.new("RGBA",(432,432),(0,0,0,0)); small=a.resize((270,270),Image.LANCZOS)
fg.paste(small,((432-270)//2,(432-270)//2),small); fg.save("res/mipmap-xxxhdpi/ic_launcher_foreground.png")
legacy.resize((512,512),Image.LANCZOS).save("/tmp/icon_preview.png")