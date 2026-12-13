import math, numpy as np
from PIL import Image, ImageDraw, ImageFilter, ImageChops

S = 1024  # supersample canvas

def lerp(a,b,t): return tuple(int(a[i]+(b[i]-a[i])*t) for i in range(3))

def gradient(c1, c2, angle_deg=135):
    ys, xs = np.mgrid[0:S, 0:S].astype(np.float32)
    a = math.radians(angle_deg)
    t = (xs*math.cos(a) + ys*math.sin(a)) / S
    t = (t - t.min()) / (t.max() - t.min())
    arr = np.zeros((S, S, 4), np.uint8)
    for i in range(3):
        arr[..., i] = (c1[i] + (c2[i]-c1[i]) * t).astype(np.uint8)
    arr[..., 3] = 255
    return Image.fromarray(arr, 'RGBA')

def squircle_mask(radius_frac=0.235, n=5.0):
    # superellipse = softer than a plain rounded rectangle
    ys, xs = np.mgrid[0:S, 0:S].astype(np.float32)
    x = (xs - S/2 + 0.5) / (S/2); y = (ys - S/2 + 0.5) / (S/2)
    m = (np.abs(x)**n + np.abs(y)**n) <= 1.0
    return Image.fromarray((m*255).astype(np.uint8), 'L').filter(ImageFilter.GaussianBlur(1.2))

def shadow(layer, offset=(0, 14), blur=18, alpha=70, color=(0,0,0)):
    a = layer.split()[3]
    sh = Image.new('RGBA', (S, S), color + (0,))
    sh.putalpha(a.point(lambda v: v*alpha//255))
    sh = ImageChops.offset(sh, *offset).filter(ImageFilter.GaussianBlur(blur))
    return sh

def base(c1, c2, glow=(255,255,255)):
    bg = gradient(c1, c2, 125)
    # soft light bloom top-left
    ys, xs = np.mgrid[0:S, 0:S].astype(np.float32)
    d = np.sqrt((xs - S*0.28)**2 + (ys - S*0.18)**2) / (S*0.75)
    k = np.clip(1 - d, 0, 1)**2 * 0.38
    arr = np.array(bg).astype(np.float32)
    for i in range(3):
        arr[..., i] = arr[..., i] + (glow[i] - arr[..., i]) * k
    bg = Image.fromarray(arr.astype(np.uint8), 'RGBA')
    # big translucent arcs for depth
    ov = Image.new('RGBA', (S, S), (0,0,0,0)); d = ImageDraw.Draw(ov)
    d.ellipse((S*0.45, S*0.55, S*1.45, S*1.55), fill=(255,255,255,26))
    d.ellipse((-S*0.5, -S*0.65, S*0.45, S*0.3), fill=(255,255,255,18))
    bg = Image.alpha_composite(bg, ov)
    return bg

def finish(img, mask):
    out = Image.new('RGBA', (S, S), (0,0,0,0))
    out.paste(img, (0,0), mask)
    # thin inner rim light
    rim = ImageChops.subtract(mask, mask.filter(ImageFilter.GaussianBlur(6)).point(lambda v: min(255, v*1)))
    rimimg = Image.new('RGBA', (S, S), (255,255,255,0)); rimimg.putalpha(rim.point(lambda v: v//3))
    return Image.alpha_composite(out, rimimg)

def white_glyph(draw_fn, tint=None):
    g = Image.new('RGBA', (S, S), (0,0,0,0))
    draw_fn(ImageDraw.Draw(g))
    return g

def put_glyph(bg, glyph, shadow_alpha=80):
    bg = Image.alpha_composite(bg, shadow(glyph, (0, 16), 20, shadow_alpha, (10, 20, 50)))
    return Image.alpha_composite(bg, glyph)

# ---------- contacts: person on indigo->teal ----------
def contacts():
    bg = base((58, 49, 181), (20, 140, 190))
    def draw(d):
        d.ellipse((S*0.5-S*0.15, S*0.205, S*0.5+S*0.15, S*0.205+S*0.30), fill=(255,255,255,255))
        d.pieslice((S*0.215, S*0.545, S*0.785, S*1.12), 180, 360, fill=(255,255,255,255))
    g = white_glyph(draw)
    bg = put_glyph(bg, g)
    # amber badge: little "+" for the contacts book
    badge = Image.new('RGBA', (S, S), (0,0,0,0)); d = ImageDraw.Draw(badge)
    cx, cy, r = S*0.75, S*0.30, S*0.12
    d.ellipse((cx-r, cy-r, cx+r, cy+r), fill=(255, 193, 7, 255))
    w = S*0.022; l = S*0.062
    d.rounded_rectangle((cx-l, cy-w, cx+l, cy+w), radius=w, fill=(60, 40, 0, 255))
    d.rounded_rectangle((cx-w, cy-l, cx+w, cy+l), radius=w, fill=(60, 40, 0, 255))
    bg = Image.alpha_composite(bg, shadow(badge, (0,8), 10, 70, (10,10,40)))
    return Image.alpha_composite(bg, badge)

# ---------- dialer: handset on green ----------
def bez(p0, p1, p2, p3, n=120):
    pts = []
    for i in range(n+1):
        t = i/n; u = 1-t
        x = u**3*p0[0] + 3*u*u*t*p1[0] + 3*u*t*t*p2[0] + t**3*p3[0]
        y = u**3*p0[1] + 3*u*u*t*p1[1] + 3*u*t*t*p2[1] + t**3*p3[1]
        pts.append((x, y))
    return pts

def handset(d, rot_deg=0, scale=1.0, cx=S*0.5, cy=S*0.5):
    # classic handset: a curved bar with two heavier ends
    p = bez((0.255,0.255),(0.205,0.62),(0.38,0.80),(0.745,0.745))
    p = [((x-0.5)*scale, (y-0.5)*scale) for x,y in p]
    a = math.radians(rot_deg)
    p = [(cx + (x*math.cos(a)-y*math.sin(a))*S, cy + (x*math.sin(a)+y*math.cos(a))*S) for x,y in p]
    w_mid, w_end = S*0.075, S*0.125
    n = len(p)
    for i,(x,y) in enumerate(p):
        t = i/(n-1)
        e = max(0, 1 - min(t, 1-t)/0.20)   # 1 at the ends, 0 in the middle
        r = w_mid + (w_end - w_mid) * (e**1.6)
        d.ellipse((x-r, y-r, x+r, y+r), fill=(255,255,255,255))

def dialer():
    bg = base((22, 163, 74), (6, 95, 70))
    def draw(d):
        handset(d, rot_deg=-4, scale=0.98, cx=S*0.47, cy=S*0.53)
    g = white_glyph(draw)
    bg = put_glyph(bg, g)
    # signal arcs top-right
    arcs = Image.new('RGBA', (S, S), (0,0,0,0)); d = ImageDraw.Draw(arcs)
    cx, cy = S*0.60, S*0.40
    for i, r in enumerate((S*0.15, S*0.25, S*0.35)):
        d.arc((cx-r, cy-r, cx+r, cy+r), 285, 345, fill=(255, 224, 130, 255 - i*45), width=int(S*0.045))
    bg = Image.alpha_composite(bg, shadow(arcs, (0,8), 8, 60, (0,30,10)))
    return Image.alpha_composite(bg, arcs)

# ---------- call log: clock + history arrow on amber->coral ----------
def calllog():
    bg = base((255, 138, 0), (226, 58, 79), glow=(255, 240, 200))
    cx, cy = S*0.5, S*0.5
    def draw(d):
        R = S*0.30
        # history arc, open at the top-left, with arrow head
        w = int(S*0.075)
        start, end = 215, 215+300   # degrees, clockwise in image space
        d.arc((cx-R, cy-R, cx+R, cy+R), start, end, fill=(255,255,255,255), width=w)
        # rounded start cap
        a = math.radians(start); sx, sy = cx+R*math.cos(a), cy+R*math.sin(a)
        d.ellipse((sx-w/2, sy-w/2, sx+w/2, sy+w/2), fill=(255,255,255,255))
        # arrow head at the end of the arc (tangent direction, clockwise)
        a = math.radians(end); ex, ey = cx+R*math.cos(a), cy+R*math.sin(a)
        tx, ty = -math.sin(a), math.cos(a)           # tangent (clockwise)
        nx, ny = math.cos(a), math.sin(a)            # outward normal
        L, H = S*0.115, S*0.105
        tip = (ex + tx*L*0.9, ey + ty*L*0.9)
        b1 = (ex + nx*H, ey + ny*H); b2 = (ex - nx*H, ey - ny*H)
        d.polygon([tip, b1, b2], fill=(255,255,255,255))
        # clock hands
        hw = int(S*0.05)
        d.line((cx, cy, cx, cy - S*0.17), fill=(255,255,255,255), width=hw)
        d.line((cx, cy, cx + S*0.115, cy + S*0.065), fill=(255,255,255,255), width=hw)
        for (px, py) in ((cx, cy - S*0.17), (cx + S*0.115, cy + S*0.065), (cx, cy)):
            d.ellipse((px-hw/2, py-hw/2, px+hw/2, py+hw/2), fill=(255,255,255,255))
    g = white_glyph(draw)
    bg = put_glyph(bg, g, 70)
    # tiny green "call" dot (answered call)
    dot = Image.new('RGBA', (S, S), (0,0,0,0)); d = ImageDraw.Draw(dot)
    r = S*0.075; px, py = S*0.78, S*0.74
    d.ellipse((px-r, py-r, px+r, py+r), fill=(52, 211, 120, 255), outline=(255,255,255,255), width=int(S*0.018))
    bg = Image.alpha_composite(bg, shadow(dot, (0,6), 8, 70, (60,0,10)))
    return Image.alpha_composite(bg, dot)

if __name__ == '__main__':
    import os, sys
    res = sys.argv[1]
    mask = squircle_mask()
    sizes = {'mdpi':48, 'hdpi':72, 'xhdpi':96, 'xxhdpi':144, 'xxxhdpi':192}
    for name, fn in (('ic_contacts', contacts), ('ic_dialer', dialer), ('ic_call_log', calllog)):
        img = finish(fn(), mask)
        img.save(f'/home/claude/gen/{name}_1024.png')
        for dens, px in sizes.items():
            out = img.resize((px, px), Image.LANCZOS)
            os.makedirs(f'{res}/mipmap-{dens}', exist_ok=True)
            out.save(f'{res}/mipmap-{dens}/{name}.png', optimize=True)
    prev = Image.new('RGBA', (1500, 520), (235,238,243,255))
    for i, n in enumerate(('ic_contacts','ic_dialer','ic_call_log')):
        im = Image.open(f'/home/claude/gen/{n}_1024.png').resize((460, 460), Image.LANCZOS)
        prev.paste(im, (20 + i*495, 30), im)
    prev.save('/home/claude/icons_new.png')