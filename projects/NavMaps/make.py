from PIL import Image, ImageDraw, ImageFilter
import math

S = 2048          # ציור בגודל גדול ואז הקטנה (החלקה)
k = S / 1024.0
def P(x, y): return (x * k, y * k)
def PL(pts): return [P(x, y) for x, y in pts]

# --- רקע: מעבר צבע באלכסון ---
bg = Image.new("RGB", (S, S))
px = bg.load()
c1, c2 = (45, 155, 255), (14, 52, 170)
for y in range(S):
    for x in range(S):
        t = (x * 0.35 + y * 0.65) / S
        px[x, y] = tuple(int(c1[i] + (c2[i] - c1[i]) * t) for i in range(3))
img = bg.convert("RGBA")

# --- מפה עדינה ברקע: כבישים ---
roads = Image.new("RGBA", (S, S), (0, 0, 0, 0))
d = ImageDraw.Draw(roads)
def road(pts, w, a):
    d.line(PL(pts), fill=(255, 255, 255, a), width=int(w * k), joint="curve")
road([(-50, 300), (300, 330), (620, 250), (1100, 300)], 46, 46)
road([(-50, 820), (260, 700), (520, 760), (1100, 640)], 40, 40)
road([(180, -50), (240, 400), (170, 760), (260, 1100)], 38, 36)
road([(760, -50), (700, 360), (820, 700), (760, 1100)], 44, 42)
road([(-50, 560), (500, 520), (1100, 480)], 30, 30)
img = Image.alpha_composite(img, roads)

# --- מסלול מקווקו ---
route = Image.new("RGBA", (S, S), (0, 0, 0, 0))
d = ImageDraw.Draw(route)
pts = [(150, 930), (260, 800), (330, 700), (390, 610)]
for i in range(len(pts) - 1):
    (x0, y0), (x1, y1) = pts[i], pts[i + 1]
    n = 6
    for j in range(n):
        if j % 2 == 0:
            a = j / n; b = (j + 1) / n
            d.line(PL([(x0 + (x1 - x0) * a, y0 + (y1 - y0) * a), (x0 + (x1 - x0) * b, y0 + (y1 - y0) * b)]),
                   fill=(160, 235, 255, 230), width=int(26 * k))
d.ellipse([P(150 - 30, 930 - 30), P(150 + 30, 930 + 30)], fill=(160, 235, 255, 255))
img = Image.alpha_composite(img, route)

# --- חץ ניווט עם צל ---
cx = 470
tip, right, notch, left = (cx, 140), (cx + 215, 690), (cx, 560), (cx - 215, 690)
shadow = Image.new("RGBA", (S, S), (0, 0, 0, 0))
ImageDraw.Draw(shadow).polygon(PL([(x + 14, y + 26) for x, y in (tip, right, notch, left)]), fill=(0, 20, 80, 150))
shadow = shadow.filter(ImageFilter.GaussianBlur(22 * k))
img = Image.alpha_composite(img, shadow)
arrow = Image.new("RGBA", (S, S), (0, 0, 0, 0))
d = ImageDraw.Draw(arrow)
d.polygon(PL([tip, right, notch]), fill=(255, 255, 255, 255))
d.polygon(PL([tip, notch, left]), fill=(205, 224, 255, 255))
img = Image.alpha_composite(img, arrow)

# --- תג "בלי אינטרנט": עיגול כתום עם סמל wifi חצוי ---
bx, by, br = 760, 770, 165
badge = Image.new("RGBA", (S, S), (0, 0, 0, 0))
d = ImageDraw.Draw(badge)
d.ellipse([P(bx - br - 18, by - br - 18), P(bx + br + 18, by + br + 18)], fill=(255, 255, 255, 255))
d.ellipse([P(bx - br, by - br), P(bx + br, by + br)], fill=(255, 107, 53, 255))
# wifi: שלושה קשתות ונקודה
wx, wy = bx, by + 58
for r, w in ((120, 26), (80, 26), (40, 26)):
    d.arc([P(wx - r, wy - r), P(wx + r, wy + r)], start=225, end=315, fill=(255, 255, 255, 255), width=int(w * k))
d.ellipse([P(wx - 16, wy - 16), P(wx + 16, wy + 16)], fill=(255, 255, 255, 255))
# קו חוצה
d.line(PL([(bx - 105, by - 105), (bx + 105, by + 105)]), fill=(255, 107, 53, 255), width=int(54 * k))
d.line(PL([(bx - 105, by - 105), (bx + 105, by + 105)]), fill=(255, 255, 255, 255), width=int(28 * k))
img = Image.alpha_composite(img, badge)

# --- חיתוך לריבוע מעוגל ---
mask = Image.new("L", (S, S), 0)
ImageDraw.Draw(mask).rounded_rectangle([0, 0, S - 1, S - 1], radius=int(S * 0.22), fill=255)
out = Image.new("RGBA", (S, S), (0, 0, 0, 0))
out.paste(img, (0, 0), mask)

import os
base = "/home/claude/NavMaps/app/src/main/res"
for name, px_ in (("mdpi", 48), ("hdpi", 72), ("xhdpi", 96), ("xxhdpi", 144), ("xxxhdpi", 192)):
    d_ = f"{base}/mipmap-{name}"
    os.makedirs(d_, exist_ok=True)
    out.resize((px_, px_), Image.LANCZOS).save(f"{d_}/ic_launcher.png")
out.resize((512, 512), Image.LANCZOS).save("/mnt/user-data/outputs/NavMaps_icon_512.png")