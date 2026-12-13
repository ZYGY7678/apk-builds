from PIL import Image, ImageDraw, ImageFilter
import math

S = 1024  # supersample canvas

def lerp(a, b, t): return tuple(int(a[i] + (b[i]-a[i])*t) for i in range(3))

def make():
    # background: deep green-black vertical gradient in a rounded square
    bg = Image.new('RGBA', (S, S), (0,0,0,0))
    grad = Image.new('RGBA', (S, S))
    gp = grad.load()
    top, bot = (22, 70, 52), (6, 22, 17)
    for y in range(S):
        c = lerp(top, bot, y / (S-1))
        for x in range(S):
            gp[x, y] = c + (255,)
    mask = Image.new('L', (S, S), 0)
    ImageDraw.Draw(mask).rounded_rectangle([0, 0, S-1, S-1], radius=int(S*0.22), fill=255)
    bg.paste(grad, (0, 0), mask)

    d = ImageDraw.Draw(bg)
    accent = (61, 220, 151, 255)      # 3DDC97
    white = (255, 255, 255, 255)

    # soft glow behind note
    glow = Image.new('RGBA', (S, S), (0,0,0,0))
    ImageDraw.Draw(glow).ellipse([S*0.22, S*0.18, S*0.78, S*0.74], fill=(61,220,151,70))
    glow = glow.filter(ImageFilter.GaussianBlur(S*0.06))
    bg.alpha_composite(glow)
    d = ImageDraw.Draw(bg)

    # --- big beamed double note (green) ---
    nh_w, nh_h = S*0.17, S*0.125
    stem_w = S*0.045
    # note heads (tilted ellipses) drawn on separate layer for rotation
    def head(cx, cy):
        layer = Image.new('RGBA', (S, S), (0,0,0,0))
        ImageDraw.Draw(layer).ellipse([cx-nh_w, cy-nh_h, cx+nh_w, cy+nh_h], fill=accent)
        return layer.rotate(22, center=(cx, cy), resample=Image.BICUBIC)
    h1 = (S*0.33, S*0.50)
    h2 = (S*0.60, S*0.43)
    bg.alpha_composite(head(*h1))
    bg.alpha_composite(head(*h2))
    d = ImageDraw.Draw(bg)
    # stems on right edge of heads
    s1x = h1[0] + nh_w*0.86
    s2x = h2[0] + nh_w*0.86
    ytop1, ytop2 = S*0.20, S*0.13
    d.rectangle([s1x - stem_w, ytop1, s1x, h1[1]], fill=accent)
    d.rectangle([s2x - stem_w, ytop2, s2x, h2[1]], fill=accent)
    # beam
    d.polygon([(s1x - stem_w, ytop1), (s2x, ytop2), (s2x, ytop2 + S*0.085), (s1x - stem_w, ytop1 + S*0.085)], fill=accent)

    # --- keypad row at bottom: 3 rounded keys (the "key" in KeyPlayer) ---
    kw, kh, gap = S*0.17, S*0.13, S*0.035
    total = 3*kw + 2*gap
    x0 = (S - total)/2
    y0 = S*0.69
    for i in range(3):
        x = x0 + i*(kw+gap)
        d.rounded_rectangle([x, y0, x+kw, y0+kh], radius=S*0.035, fill=(255,255,255,235))
    # tiny play triangle on middle key, dark
    mx = x0 + (kw+gap) + kw/2
    my = y0 + kh/2
    r = kh*0.30
    d.polygon([(mx - r*0.75, my - r), (mx + r*1.05, my), (mx - r*0.75, my + r)], fill=(10, 40, 30, 255))
    # side keys: small bars (prev / next feel)
    for i, off in ((0, -1), (2, 1)):
        x = x0 + i*(kw+gap) + kw/2
        d.rounded_rectangle([x - kw*0.22, my - kh*0.07, x + kw*0.22, my + kh*0.07], radius=kh*0.07, fill=(10, 40, 30, 255))

    # subtle top highlight
    hl = Image.new('RGBA', (S, S), (0,0,0,0))
    ImageDraw.Draw(hl).rounded_rectangle([0, 0, S-1, S*0.5], radius=int(S*0.22), fill=(255,255,255,14))
    hl_mask = Image.new('L', (S,S), 0)
    ImageDraw.Draw(hl_mask).rounded_rectangle([0,0,S-1,S-1], radius=int(S*0.22), fill=255)
    out = Image.new('RGBA', (S,S), (0,0,0,0))
    out.alpha_composite(bg)
    tmp = Image.new('RGBA', (S,S), (0,0,0,0)); tmp.paste(hl, (0,0), hl_mask)
    out.alpha_composite(tmp)
    return out

icon = make()
icon.save('icon_1024.png')
for name, px in [('mdpi',48),('hdpi',72),('xhdpi',96),('xxhdpi',144),('xxxhdpi',192)]:
    icon.resize((px,px), Image.LANCZOS).save(f'ic_{name}.png')

# preview on gray
prev = Image.new('RGBA', (900, 300), (110,110,110,255))
for i, px in enumerate([256, 144, 96, 48]):
    im = icon.resize((px,px), Image.LANCZOS)
    prev.alpha_composite(im, (20 + sum([276,164,116][:i]), 20))
prev.save('preview.png')
print('ok')