package com.example.navmaps;

import org.mapsforge.core.model.LatLong;
import org.mapsforge.core.model.Tag;
import org.mapsforge.core.model.Tile;
import org.mapsforge.map.datastore.MapReadResult;
import org.mapsforge.map.datastore.PointOfInterest;
import org.mapsforge.map.datastore.Way;
import org.mapsforge.map.reader.MapFile;
import org.mapsforge.map.reader.header.MapFileInfo;

import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * חיפוש שמות (רחובות, ערים, מקומות, כתובות) ישירות בתוך קובץ המפה (.map), בלי אינטרנט.
 * קורא אריחים, קודם ברמת זום נמוכה (ערים) ואחר כך בטבעות סביב המיקום (רחובות ומקומות).
 */
public final class MapSearch {
    private MapSearch() {}

    public static final class Hit {
        public String title = "", sub = "", key = "";
        public double lat, lon, score;
        public boolean place;
    }

    public interface Cancel { boolean isCancelled(); }

    private static final long TIME_LIMIT_MS = 25000;

    // ---------- נרמול טקסט ----------
    static String norm(String s) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char ch = s.charAt(i);
            if (ch >= 0x0591 && ch <= 0x05C7) continue; // ניקוד וטעמים
            if (ch == '\'' || ch == '"' || ch == '׳' || ch == '״' || ch == '`' || ch == '´' || ch == '-' || ch == ',' || ch == '.' || ch == '–') {
                if (ch == '-' || ch == ',' || ch == '.' || ch == '–') b.append(' ');
                continue;
            }
            b.append(Character.toLowerCase(ch));
        }
        return b.toString().trim().replaceAll("\\s+", " ");
    }

    private static String placeHe(String p) {
        if ("city".equals(p)) return "עיר";
        if ("town".equals(p)) return "עיירה";
        if ("village".equals(p) || "hamlet".equals(p)) return "יישוב";
        if ("suburb".equals(p) || "neighbourhood".equals(p) || "quarter".equals(p)) return "שכונה";
        return "מקום";
    }

    private static final class Ctx {
        final List<String> tokens = new ArrayList<String>();
        final List<String> nums = new ArrayList<String>();
        String q;
        double refLat, refLon;
        final List<Hit> hits = new ArrayList<Hit>();
        final Set<String> seen = new HashSet<String>();
    }

    // ---------- חיפוש ----------
    public static List<Hit> search(File f, String query, double refLat, double refLon, int limit, Cancel cancel) throws Exception {
        Ctx c = new Ctx();
        c.q = norm(query);
        for (String t : c.q.split(" ")) {
            if (t.length() == 0) continue;
            if (t.equals("רחוב") || t.equals("רח") || t.equals("ברחוב") || t.equals("street") || t.equals("st")) continue;
            boolean digits = true;
            for (int i = 0; i < t.length(); i++) if (!Character.isDigit(t.charAt(i))) { digits = false; break; }
            if (digits) c.nums.add(t); else c.tokens.add(t);
        }
        if (c.tokens.isEmpty()) return new ArrayList<Hit>();

        MapFile mf = new MapFile(f, "he");
        try {
            MapFileInfo info = mf.getMapFileInfo();
            int ts = info.tilePixelSize > 0 ? info.tilePixelSize : 256;
            double minLa = info.boundingBox.minLatitude, maxLa = info.boundingBox.maxLatitude;
            double minLo = info.boundingBox.minLongitude, maxLo = info.boundingBox.maxLongitude;
            c.refLat = Double.isNaN(refLat) ? (minLa + maxLa) / 2 : refLat;
            c.refLon = Double.isNaN(refLon) ? (minLo + maxLo) / 2 : refLon;
            long t0 = System.currentTimeMillis();

            // --- שלב 1: ערים ויישובים (זום נמוך, כל המפה) ---
            if (info.numberOfSubFiles > 1) {
                int z = clamp(10, info.zoomLevelMin, info.zoomLevelMax);
                int x0 = tileX(minLo, z), x1 = tileX(maxLo, z), y0 = tileY(maxLa, z), y1 = tileY(minLa, z);
                int count = 0;
                for (int x = x0; x <= x1 && count < 300; x++)
                    for (int y = y0; y <= y1 && count < 300; y++) {
                        if (cancel.isCancelled()) return new ArrayList<Hit>();
                        readTile(mf, c, x, y, z, ts);
                        count++;
                    }
            }
            boolean exactPlace = false;
            for (Hit h : c.hits) if (h.place && norm(h.title).equals(c.q)) { exactPlace = true; break; }

            // --- שלב 2: טבעות אריחים סביב המיקום (רחובות, מקומות, כתובות) ---
            if (!exactPlace) {
                int z = clamp(14, info.zoomLevelMin, info.zoomLevelMax);
                int x0 = tileX(minLo, z), x1 = tileX(maxLo, z), y0 = tileY(maxLa, z), y1 = tileY(minLa, z);
                int cx = Math.max(x0, Math.min(x1, tileX(c.refLon, z)));
                int cy = Math.max(y0, Math.min(y1, tileY(c.refLat, z)));
                int maxR = Math.max(Math.max(cx - x0, x1 - cx), Math.max(cy - y0, y1 - cy));
                int before = c.hits.size();
                for (int r = 0; r <= maxR; r++) {
                    for (int x = cx - r; x <= cx + r; x++) {
                        for (int y = cy - r; y <= cy + r; y++) {
                            boolean ring = (Math.abs(x - cx) == r || Math.abs(y - cy) == r);
                            if (!ring || x < x0 || x > x1 || y < y0 || y > y1) continue;
                            if (cancel.isCancelled()) return new ArrayList<Hit>();
                            readTile(mf, c, x, y, z, ts);
                        }
                    }
                    if (c.hits.size() - before >= limit * 2 && r >= 1) break;
                    if (System.currentTimeMillis() - t0 > TIME_LIMIT_MS) break;
                    if (c.hits.size() > 4000) trim(c, 1000);
                }
            }
            return finish(c, limit);
        } finally {
            try { mf.close(); } catch (Throwable ignored) {}
        }
    }

    private static int clamp(int v, int lo, int hi) { return Math.max(lo, Math.min(hi, v)); }

    private static int tileX(double lon, int z) {
        return (int) Math.floor((lon + 180.0) / 360.0 * (1L << z));
    }

    private static int tileY(double lat, int z) {
        double r = Math.toRadians(lat);
        double y = (1 - Math.log(Math.tan(r) + 1 / Math.cos(r)) / Math.PI) / 2 * (1L << z);
        return (int) Math.floor(y);
    }

    private static void readTile(MapFile mf, Ctx c, int x, int y, int z, int ts) {
        try {
            MapReadResult res = mf.readMapData(new Tile(x, y, (byte) z, ts));
            if (res == null) return;
            if (res.pointOfInterests != null)
                for (PointOfInterest p : res.pointOfInterests)
                    consider(c, p.tags, p.position.latitude, p.position.longitude);
            if (res.ways != null)
                for (Way w : res.ways) {
                    LatLong pos = w.labelPosition;
                    if (pos == null && w.latLongs != null && w.latLongs.length > 0 && w.latLongs[0].length > 0)
                        pos = w.latLongs[0][w.latLongs[0].length / 2];
                    if (pos != null) consider(c, w.tags, pos.latitude, pos.longitude);
                }
        } catch (Throwable ignored) { /* אריח בעייתי - ממשיכים */ }
    }

    private static void consider(Ctx c, List<Tag> tags, double lat, double lon) {
        String name = null, street = "", num = "", city = "", place = null, highway = null, other = null;
        for (Tag t : tags) {
            String k = t.key, v = t.value;
            if (v == null) continue;
            if ("name".equals(k)) name = v;
            else if ("addr:street".equals(k)) street = v;
            else if ("addr:housenumber".equals(k)) num = v;
            else if ("addr:city".equals(k)) city = v;
            else if ("place".equals(k)) place = v;
            else if ("highway".equals(k)) highway = v;
            else if (other == null && ("amenity".equals(k) || "shop".equals(k) || "tourism".equals(k)
                    || "leisure".equals(k) || "historic".equals(k))) other = v;
        }
        if (name == null && !(street.length() > 0 && num.length() > 0)) return;
        String title = name != null ? name : street + " " + num;
        String hay = norm(title + " " + street + " " + num + " " + city);
        for (String t : c.tokens) if (!hay.contains(t)) return;
        String nn = norm(num);
        boolean numMatch = false;
        if (!c.nums.isEmpty() && nn.length() > 0) {
            if (!c.nums.contains(nn)) return;
            numMatch = true;
        }
        double dLat = (lat - c.refLat) * 111.32;
        double dLon = (lon - c.refLon) * 111.32 * Math.cos(Math.toRadians(c.refLat));
        double score = Math.sqrt(dLat * dLat + dLon * dLon);
        String nt = norm(title);
        if (nt.equals(c.q)) score -= 5; else if (nt.startsWith(c.q)) score -= 2;
        if (numMatch) score -= 8;
        Hit h = new Hit();
        h.place = place != null;
        if (h.place) score = Math.max(0, score - 15);
        h.title = title;
        String sub = place != null ? placeHe(place) : highway != null ? "רחוב" : other != null ? other : "";
        if (city.length() > 0) sub = sub.length() > 0 ? sub + ", " + city : city;
        else if (name != null && street.length() > 0 && num.length() > 0) sub = street + " " + num;
        h.sub = sub;
        h.lat = lat; h.lon = lon; h.score = score;
        h.key = nt + "|" + Math.round(lat / 0.002) + "," + Math.round(lon / 0.002);
        if (c.seen.add(h.key)) c.hits.add(h);
    }

    private static void sort(List<Hit> l) {
        Collections.sort(l, new Comparator<Hit>() {
            public int compare(Hit a, Hit b) { return Double.compare(a.score, b.score); }
        });
    }

    private static void trim(Ctx c, int keep) {
        sort(c.hits);
        while (c.hits.size() > keep) c.hits.remove(c.hits.size() - 1);
    }

    /** ממיין, ממזג כפילויות קרובות (רחוב שנחתך לכמה קטעים) ומחזיר את הטובים ביותר. */
    private static List<Hit> finish(Ctx c, int limit) {
        sort(c.hits);
        List<Hit> out = new ArrayList<Hit>();
        for (Hit h : c.hits) {
            boolean dup = false;
            String n = norm(h.title);
            for (Hit o : out) {
                if (!norm(o.title).equals(n)) continue;
                double dLat = (h.lat - o.lat) * 111.32;
                double dLon = (h.lon - o.lon) * 111.32 * Math.cos(Math.toRadians(o.lat));
                if (dLat * dLat + dLon * dLon < 9.0) { dup = true; break; } // פחות מ-3 ק"מ
            }
            if (!dup) out.add(h);
            if (out.size() >= limit) break;
        }
        return out;
    }
}