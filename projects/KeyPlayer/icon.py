import math
import numpy as np
from PIL import Image, ImageDraw, ImageFilter

SS = 4

def note_mask(size, pad=0.0):
    """White beamed-eighth-notes silhouette on transparent (L mask), in a size x size box.
    pad = fraction of the box kept empty on each side."""
    S = size * SS
    m = Image.new("L", (S, S), 0)
    d = ImageDraw.Draw(m)
    # design on a 100x100 grid, note spans roughly x 20..82, y 22..80
    sc = S * (1 - 2 * pad) / 100.0
    off = S * pad
    # shift so the visual centre (x~51,y~51) sits at the grid centre
    cx0, cy0 = 51, 51
    def P(x, y):
        return (off + (x - cx0 + 50) * sc, off + (y - cy0 + 50) * sc)

    def head(cx, cy, rx=13.5, ry=10, ang=-24):
        pts = []
        a = math.radians(ang)
        for i in range(90):
            t = 2 * math.pi * i / 90
            x = rx * math.cos(t); y = ry * math.sin(t)
            xr = x * math.cos(a) - y * math.sin(a)
            yr = x * math.sin(a) + y * math.cos(a)
            pts.append(P(cx + xr, cy + yr))
        d.polygon(pts, fill=255)

    head(33, 71)
    head(68, 64)
    sw = 6.0
    # stems
    d.polygon([P(43.0, 28), P(43.0 + sw, 28), P(43.0 + sw, 70), P(43.0, 70)], fill=255)
    d.polygon([P(78.0, 21), P(78.0 + sw, 21), P(78.0 + sw, 63), P(78.0, 63)], fill=255)
    # beam (slightly sloped)
    d.polygon([P(43.0, 27), P(84.0, 19), P(84.0, 33), P(43.0, 41)], fill=255)
    return m.resize((size, size), Image.LANCZOS)

def gradient(size, c1, c2):
    y, x = np.mgrid[0:size, 0:size].astype(np.float32)
    t = (x * 0.35 + y * 0.65) / (size * 1.0)
    t = np.clip(t, 0, 1)[..., None]
    a = np.array(c1, np.float32); b = np.array(c2, np.float32)
    arr = (a * (1 - t) + b * t).astype(np.uint8)
    return Image.fromarray(arr, "RGB")

def keypad_dots(size, color=(255, 255, 255), alpha=34):
    S = size * SS
    lay = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    d = ImageDraw.Draw(lay)
    r = S * 0.026
    gx = S * 0.095; gy = S * 0.095
    x0 = S * 0.70; y0 = S * 0.60
    for i in range(3):
        for j in range(4):
            cx = x0 + i * gx; cy = y0 + j * gy
            d.ellipse([cx - r, cy - r, cx + r, cy + r], fill=color + (alpha,))
    return lay.resize((size, size), Image.LANCZOS)

def art(size, c1=(108, 76, 255), c2=(0, 184, 230), dots=False, rounded=True, radius=0.225):
    """Full-colour icon. rounded=True -> transparent corners (launcher). False -> full-bleed square."""
    bg = gradient(size, c1, c2).convert("RGBA")
    # soft highlight at top-left
    hl = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    hd = ImageDraw.Draw(hl)
    hd.ellipse([-size * 0.3, -size * 0.55, size * 0.9, size * 0.5], fill=(255, 255, 255, 30))
    hl = hl.filter(ImageFilter.GaussianBlur(size * 0.04))
    bg = Image.alpha_composite(bg, hl)
    if dots:
        bg = Image.alpha_composite(bg, keypad_dots(size))
    mask = note_mask(size, pad=0.17)
    # drop shadow
    sh = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    shm = mask.filter(ImageFilter.GaussianBlur(size * 0.018))
    sh.putalpha(shm.point(lambda v: int(v * 0.28)))
    sh = sh.transform(sh.size, Image.AFFINE, (1, 0, 0, 0, 1, -size * 0.014))
    bg = Image.alpha_composite(bg, sh)
    white = Image.new("RGBA", (size, size), (255, 255, 255, 255))
    white.putalpha(mask)
    bg = Image.alpha_composite(bg, white)
    if rounded:
        S = size * SS
        rm = Image.new("L", (S, S), 0)
        ImageDraw.Draw(rm).rounded_rectangle([0, 0, S - 1, S - 1], radius=int(S * radius), fill=255)
        rm = rm.resize((size, size), Image.LANCZOS)
        out = Image.new("RGBA", (size, size), (0, 0, 0, 0))
        out.paste(bg, (0, 0), rm)
        return out
    return bg

def stat(size):
    """Monochrome white silhouette for the notification small icon."""
    mask = note_mask(size, pad=0.10)
    out = Image.new("RGBA", (size, size), (255, 255, 255, 255))
    out.putalpha(mask)
    return out