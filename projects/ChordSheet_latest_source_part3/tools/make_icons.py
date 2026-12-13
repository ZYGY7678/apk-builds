#!/usr/bin/env python3
"""Builds app/src/main/res/mipmap-*/ic_launcher.png from tools/icon_xxxhdpi.png.b64 (192 px master)."""
import base64, io, os, sys
from PIL import Image

root = sys.argv[1] if len(sys.argv) > 1 else "."
master = Image.open(io.BytesIO(base64.b64decode(open(os.path.join(root, "tools/icon_xxxhdpi.png.b64")).read()))).convert("RGBA")
for name, px in (("mdpi", 48), ("hdpi", 72), ("xhdpi", 96), ("xxhdpi", 144), ("xxxhdpi", 192)):
    d = os.path.join(root, "app/src/main/res/mipmap-" + name)
    os.makedirs(d, exist_ok=True)
    img = master if px == 192 else master.resize((px, px), Image.LANCZOS)
    img.save(os.path.join(d, "ic_launcher.png"), "PNG", optimize=True)
    print("icon", name, px)
