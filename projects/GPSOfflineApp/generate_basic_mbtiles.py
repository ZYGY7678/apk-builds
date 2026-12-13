#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
מייצר קובץ israel-basic.mbtiles - מפת בסיס אופליין פשוטה לישראל
(קו חוף, גבולות מדינה משוערים, עיירות מרכזיות ורשת קואורדינטות),
בפורמט MBTiles תקני (SQLite) שניתן לקרוא ע"י osmdroid (MBTilesFileArchive).

הערה: זו מפת סקיצה בסיסית להתמצאות כללית בלבד (לא מפת רחובות מפורטת).
"""

import io
import math
import os
import sqlite3

from PIL import Image, ImageDraw, ImageFont

OUT_PATH = "/home/claude/maptiles/israel-basic.mbtiles"
TILE_SIZE = 256
MIN_ZOOM = 6
MAX_ZOOM = 10

# תיבת תצוגה (קצת יותר רחבה מגבולות ישראל)
LON_MIN, LON_MAX = 33.6, 36.1
LAT_MIN, LAT_MAX = 29.3, 33.45

FONT_PATH = "/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf"
FONT_BOLD_PATH = "/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf"

# קו מתאר משוער של ישראל (קו חוף + גבולות) - לאוריינטציה כללית בלבד
ISRAEL_OUTLINE = [
    (35.10, 33.09),  # ראש הנקרה
    (34.98, 32.83),  # חיפה
    (34.80, 32.30),  # נתניה
    (34.78, 32.08),  # תל אביב
    (34.64, 31.80),  # אשדוד
    (34.50, 31.50),  # אשקלון
    (34.24, 31.22),  # רפיח
    (34.27, 30.90),
    (34.42, 30.60),
    (34.65, 30.30),
    (34.92, 29.95),
    (34.97, 29.55),  # אילת
    (35.40, 30.10),
    (35.50, 30.60),
    (35.42, 31.05),  # ים המלח
    (35.55, 31.50),
    (35.55, 32.00),
    (35.65, 32.45),  # בית שאן
    (35.62, 32.72),  # הכנרת
    (35.70, 32.93),
    (35.57, 33.10),  # מטולה
]

# קטע קו החוף (לשם ציור הים התיכון)
COASTLINE = ISRAEL_OUTLINE[0:7]

CITIES = [
    (35.2137, 31.7683, "ירושלים"),
    (34.7818, 32.0853, "תל אביב"),
    (34.9896, 32.7940, "חיפה"),
    (34.7913, 31.2520, "באר שבע"),
    (34.9482, 29.5577, "אילת"),
    (35.2994, 32.7021, "נצרת"),
    (35.5312, 32.7959, "טבריה"),
    (34.6500, 31.8044, "אשדוד"),
    (34.8533, 32.3328, "נתניה"),
]

COLOR_BG = (245, 240, 230)       # יבשה כללית
COLOR_SEA = (168, 208, 232)      # ים תיכון
COLOR_ISRAEL = (217, 234, 211)   # שטח ישראל
COLOR_BORDER = (90, 140, 70)     # קו גבול
COLOR_GRID = (200, 195, 185)
COLOR_GRID_TEXT = (130, 125, 115)
COLOR_CITY_DOT = (180, 60, 50)
COLOR_CITY_TEXT = (40, 40, 40)


def lonlat_to_global_px(lon, lat, zoom):
    n = 2 ** zoom
    x = (lon + 180.0) / 360.0 * n * TILE_SIZE
    lat_rad = math.radians(lat)
    y = (1.0 - math.log(math.tan(lat_rad) + 1.0 / math.cos(lat_rad)) / math.pi) / 2.0 * n * TILE_SIZE
    return x, y


def tile_range(zoom):
    x0, y0 = lonlat_to_global_px(LON_MIN, LAT_MAX, zoom)
    x1, y1 = lonlat_to_global_px(LON_MAX, LAT_MIN, zoom)
    tx0, ty0 = int(x0 // TILE_SIZE), int(y0 // TILE_SIZE)
    tx1, ty1 = int(x1 // TILE_SIZE), int(y1 // TILE_SIZE)
    n = 2 ** zoom
    tx0, tx1 = max(0, tx0), min(n - 1, tx1)
    ty0, ty1 = max(0, ty0), min(n - 1, ty1)
    return range(tx0, tx1 + 1), range(ty0, ty1 + 1)


def poly_to_pixels(poly, zoom, tx, ty):
    pts = []
    for lon, lat in poly:
        gx, gy = lonlat_to_global_px(lon, lat, zoom)
        pts.append((gx - tx * TILE_SIZE, gy - ty * TILE_SIZE))
    return pts


def grid_step(zoom):
    if zoom <= 7:
        return 1.0
    elif zoom <= 9:
        return 0.5
    else:
        return 0.25


def frange(start, stop, step):
    vals = []
    v = math.floor(start / step) * step
    while v <= stop + step:
        vals.append(round(v, 4))
        v += step
    return vals


def render_tile(zoom, tx, ty, font_small, font_city):
    img = Image.new("RGB", (TILE_SIZE, TILE_SIZE), COLOR_BG)
    draw = ImageDraw.Draw(img)

    # ים תיכון
    sea_poly = poly_to_pixels(COASTLINE, zoom, tx, ty)
    west_edge = [poly_to_pixels([(33.4, lat)], zoom, tx, ty)[0] for (_, lat) in reversed(COASTLINE)]
    draw.polygon(sea_poly + west_edge, fill=COLOR_SEA)

    # שטח ישראל
    israel_poly = poly_to_pixels(ISRAEL_OUTLINE, zoom, tx, ty)
    draw.polygon(israel_poly, fill=COLOR_ISRAEL, outline=COLOR_BORDER, width=2)

    # רשת קואורדינטות
    step = grid_step(zoom)
    tile_lon0 = (tx * TILE_SIZE / (2 ** zoom * TILE_SIZE)) * 360.0 - 180.0
    tile_lon1 = ((tx + 1) * TILE_SIZE / (2 ** zoom * TILE_SIZE)) * 360.0 - 180.0

    def y_to_lat(py_global):
        n = 2 ** zoom
        yfrac = py_global / (n * TILE_SIZE)
        return math.degrees(math.atan(math.sinh(math.pi * (1 - 2 * yfrac))))

    tile_lat0 = y_to_lat(ty * TILE_SIZE)
    tile_lat1 = y_to_lat((ty + 1) * TILE_SIZE)

    for lon in frange(tile_lon0 - step, tile_lon1 + step, step):
        gx, _ = lonlat_to_global_px(lon, 0, zoom)
        px = gx - tx * TILE_SIZE
        if -5 <= px <= TILE_SIZE + 5:
            draw.line([(px, 0), (px, TILE_SIZE)], fill=COLOR_GRID, width=1)
            if zoom <= 9:
                draw.text((px + 2, 2), f"{lon:g}", fill=COLOR_GRID_TEXT, font=font_small)

    for lat in frange(min(tile_lat0, tile_lat1) - step, max(tile_lat0, tile_lat1) + step, step):
        _, gy = lonlat_to_global_px(0, lat, zoom)
        py = gy - ty * TILE_SIZE
        if -5 <= py <= TILE_SIZE + 5:
            draw.line([(0, py), (TILE_SIZE, py)], fill=COLOR_GRID, width=1)
            if zoom <= 9:
                draw.text((2, py + 2), f"{lat:g}", fill=COLOR_GRID_TEXT, font=font_small)

    # עיירות
    for lon, lat, name in CITIES:
        gx, gy = lonlat_to_global_px(lon, lat, zoom)
        px, py = gx - tx * TILE_SIZE, gy - ty * TILE_SIZE
        if -20 <= px <= TILE_SIZE + 80 and -20 <= py <= TILE_SIZE + 20:
            r = 4 if zoom >= 8 else 3
            draw.ellipse([px - r, py - r, px + r, py + r], fill=COLOR_CITY_DOT, outline=(255, 255, 255))
            if zoom >= 7:
                draw.text((px + r + 3, py - 8), name, fill=COLOR_CITY_TEXT, font=font_city)

    return img


def main():
    os.makedirs(os.path.dirname(OUT_PATH), exist_ok=True)
    if os.path.exists(OUT_PATH):
        os.remove(OUT_PATH)

    conn = sqlite3.connect(OUT_PATH)
    cur = conn.cursor()
    cur.execute("CREATE TABLE metadata (name TEXT, value TEXT)")
    cur.execute("CREATE TABLE tiles (zoom_level INTEGER, tile_column INTEGER, tile_row INTEGER, tile_data BLOB)")
    cur.execute("CREATE UNIQUE INDEX tile_index ON tiles (zoom_level, tile_column, tile_row)")

    metadata = {
        "name": "Israel Basic Offline Map",
        "type": "baselayer",
        "version": "1.0",
        "description": "Basic offline reference map of Israel (coastline, borders, major cities, coordinate grid)",
        "format": "png",
        "minzoom": str(MIN_ZOOM),
        "maxzoom": str(MAX_ZOOM),
        "bounds": f"{LON_MIN},{LAT_MIN},{LON_MAX},{LAT_MAX}",
    }
    for k, v in metadata.items():
        cur.execute("INSERT INTO metadata (name, value) VALUES (?, ?)", (k, v))

    font_small = ImageFont.truetype(FONT_PATH, 10)
    font_city = ImageFont.truetype(FONT_BOLD_PATH, 12)

    total = 0
    for zoom in range(MIN_ZOOM, MAX_ZOOM + 1):
        xs, ys = tile_range(zoom)
        for tx in xs:
            for ty in ys:
                img = render_tile(zoom, tx, ty, font_small, font_city)
                buf = io.BytesIO()
                img.save(buf, format="PNG", optimize=True)
                data = buf.getvalue()
                # MBTiles uses TMS row convention (flipped Y)
                tms_row = (2 ** zoom) - ty - 1
                cur.execute(
                    "INSERT INTO tiles (zoom_level, tile_column, tile_row, tile_data) VALUES (?, ?, ?, ?)",
                    (zoom, tx, tms_row, data),
                )
                total += 1
        print(f"zoom {zoom}: {len(list(xs))} x {len(list(ys))} tiles done")

    conn.commit()
    conn.close()
    size_kb = os.path.getsize(OUT_PATH) / 1024
    print(f"Total tiles: {total}, file size: {size_kb:.1f} KB -> {OUT_PATH}")


if __name__ == "__main__":
    main()
