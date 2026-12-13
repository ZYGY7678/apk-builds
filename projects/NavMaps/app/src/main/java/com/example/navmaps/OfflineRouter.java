package com.example.navmaps;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;

/**
 * מנוע ניתוב אופליין: בונה גרף כבישים מתוך קובץ המפה (דרך RoadSource) ומריץ עליו A*.
 * הליבה כתובה ב-Java טהור (בלי Android ובלי Mapsforge) כדי שאפשר יהיה לבדוק אותה בנפרד.
 *
 * מסלול קצר: קוראים את כל האריחים באזור שבין הנקודות. מסלול ארוך: קודם מסלול גס על אריחי זום נמוך
 * (כבישים ראשיים), ואחר כך מסלול מדויק על אריחי זום גבוה רק בסמוך למסלול הגס.
 */
public final class OfflineRouter {
    private OfflineRouter() {}

    // ================= ממשקים ותוצאה =================
    public static final class RawWay {
        public double[] lat, lon;
        public String highway, name = "", ref = "", oneway, junction, maxspeed, access, motorVehicle, bicycle, foot;
        public boolean bridge, tunnel, area;
    }

    public interface RoadSource {
        int minZoom();
        int maxZoom();
        /** מוסיף ל-out את הכבישים של אריח (x,y) בזום z, בפירוט של זום queryZ (גדול או שווה ל-z). */
        void readTile(int x, int y, int z, int queryZ, List<RawWay> out) throws Exception;
    }

    public interface Cancel { boolean isCancelled(); }

    public static final class Step {
        public double lat, lon, dist;
        public String type = "", mod = "", name = "";
        public int exit;
    }

    public static final class Result {
        public double[] lat, lon;
        public double dist, dur;
        public final List<Step> steps = new ArrayList<Step>();
    }

    // ================= קבועים =================
    private static final double M_LAT = 110574.0, M_LON = 111320.0;
    private static final int MAX_TILES = 1800;
    private static final int MAX_EDGES = 3000000;
    private static final long TIME_LIMIT_NS = 150000000000L;
    private static final double LONG_ROUTE_M = 35000;

    // ================= כניסה ראשית =================
    public static Result route(RoadSource src, double oLat, double oLon, double dLat, double dLon,
                               int profile, Cancel cancel) throws Exception {
        int mode = modeOf(profile);
        long deadline = System.nanoTime() + TIME_LIMIT_NS;
        double dist = meters(oLat, oLon, dLat, dLon);
        if (dist < 3) return trivial(oLat, oLon, dLat, dLon, mode);

        int zD = clamp(14, src.minZoom(), src.maxZoom());
        int qz = clamp(16, zD, src.maxZoom());
        int zC = clamp(10, src.minZoom(), src.maxZoom());
        boolean hierarchical = dist > LONG_ROUTE_M && zC <= zD - 3;

        if (!hierarchical) {
            double pad = Math.max(2500, dist * 0.25);
            for (int attempt = 0; attempt < 2; attempt++) {
                List<int[]> tiles = tilesInBox(Math.min(oLat, dLat) - pad / M_LAT, Math.min(oLon, dLon) - padLon(oLat, pad),
                        Math.max(oLat, dLat) + pad / M_LAT, Math.max(oLon, dLon) + padLon(oLat, pad), zD);
                if (tiles == null) {
                    if (attempt == 0) throw new Exception("המסלול ארוך מדי עבור קובץ המפה הזה");
                    break;
                }
                Pass p = runPass(src, tiles, zD, qz, mode, 3, 5000, oLat, oLon, dLat, dLon, cancel, deadline);
                if (p != null) return finish(p, oLat, oLon, dLat, dLon, mode);
                pad *= 2.2;
            }
            throw new Exception(NO_ROUTE);
        }

        // ----- מסלול ארוך: שלב גס -----
        Pass coarse = null;
        double padC = Math.max(15000, dist * 0.2);
        for (int attempt = 0; attempt < 2 && coarse == null; attempt++) {
            List<int[]> tiles = tilesInBox(Math.min(oLat, dLat) - padC / M_LAT, Math.min(oLon, dLon) - padLon(oLat, padC),
                    Math.max(oLat, dLat) + padC / M_LAT, Math.max(oLon, dLon) + padLon(oLat, padC), zC);
            if (tiles == null) break;
            coarse = runPass(src, tiles, zC, zC, mode, 150, Double.MAX_VALUE, oLat, oLon, dLat, dLon, cancel, deadline);
            padC *= 2;
        }
        if (coarse == null) throw new Exception(NO_ROUTE);

        int n = coarse.nodes.length;
        double[] pLat = new double[n + 2], pLon = new double[n + 2];
        pLat[0] = oLat; pLon[0] = oLon;
        for (int i = 0; i < n; i++) { pLat[i + 1] = coarse.g.lat(coarse.nodes[i]); pLon[i + 1] = coarse.g.lon(coarse.nodes[i]); }
        pLat[n + 1] = dLat; pLon[n + 1] = dLon;
        coarse = null; // לשחרר זיכרון לפני השלב המדויק

        for (int k = 1; k <= 2; k++) {
            List<int[]> tiles = corridorTiles(pLat, pLon, zD, k);
            if (tiles == null) {
                if (k == 1) throw new Exception("המסלול ארוך מדי עבור קובץ המפה הזה");
                break;
            }
            Pass p = runPass(src, tiles, zD, qz, mode, 3, 5000, oLat, oLon, dLat, dLon, cancel, deadline);
            if (p != null) return finish(p, oLat, oLon, dLat, dLon, mode);
        }
        throw new Exception(NO_ROUTE);
    }

    private static final String NO_ROUTE = "לא נמצא מסלול בין הנקודות במפה (בדוק שהמפה מכילה כבישים באזור)";

    private static double padLon(double lat, double padM) {
        return padM / (M_LON * Math.max(0.2, Math.cos(Math.toRadians(lat))));
    }

    private static int modeOf(int profile) {
        if (profile == 2) return 2;                              // הליכה
        if (profile == 1 || profile == 3 || profile == 4) return 1; // אופניים, אופניים חשמליים, קורקינט
        return 0;                                                // רכב, אופנוע, משאית
    }

    private static Result trivial(double oLat, double oLon, double dLat, double dLon, int mode) {
        Result r = new Result();
        r.lat = new double[]{oLat, dLat};
        r.lon = new double[]{oLon, dLon};
        r.dist = meters(oLat, oLon, dLat, dLon);
        r.dur = r.dist / connectorSpeed(mode);
        Step a = new Step(); a.type = "depart"; a.lat = oLat; a.lon = oLon; a.dist = r.dist;
        Step b = new Step(); b.type = "arrive"; b.lat = dLat; b.lon = dLon;
        r.steps.add(a); r.steps.add(b);
        return r;
    }

    private static double connectorSpeed(int mode) { return mode == 0 ? 8.0 : mode == 1 ? 4.0 : 1.4; }

    // ================= מעבר אחד: קריאת אריחים, גרף, A* =================
    private static final class Pass {
        Graph g;
        int[] nodes, edges;
        double cost;
    }

    private static Pass runPass(RoadSource src, List<int[]> tiles, int tz, int qz, int mode, double bridgeTol,
                                double snapMax, double oLat, double oLon, double dLat, double dLon,
                                Cancel cancel, long deadline) throws Exception {
        Graph g = new Graph(mode);
        List<RawWay> buf = new ArrayList<RawWay>();
        for (int[] t : tiles) {
            check(cancel, deadline);
            buf.clear();
            try { src.readTile(t[0], t[1], tz, qz, buf); } catch (OutOfMemoryError e) { throw e; } catch (Exception ignored) { /* אריח בעייתי - ממשיכים */ }
            for (RawWay w : buf) g.addRaw(w);
        }
        buf.clear();
        if (g.ne == 0) return null;
        g.bridge(bridgeTol);
        check(cancel, deadline);
        int s = g.snap(oLat, oLon, snapMax);
        int e = g.snap(dLat, dLon, snapMax);
        if (s < 0 || e < 0) return null;
        Pass p = new Pass();
        p.g = g;
        if (s == e) { p.nodes = new int[]{s}; p.edges = new int[0]; return p; }
        if (!g.astar(s, e, p, cancel, deadline)) return null;
        return p;
    }

    private static void check(Cancel c, long deadline) throws Exception {
        if (c != null && c.isCancelled()) throw new Exception("החישוב בוטל");
        if (System.nanoTime() > deadline) throw new Exception("חישוב המסלול ארך יותר מדי זמן");
    }

    // ================= אריחים =================
    private static int tileX(double lon, int z) {
        long n = 1L << z;
        int x = (int) Math.floor((lon + 180.0) / 360.0 * n);
        return (int) Math.max(0, Math.min(n - 1, x));
    }

    private static int tileY(double lat, int z) {
        long n = 1L << z;
        double l = Math.max(-85.05, Math.min(85.05, lat));
        double r = Math.toRadians(l);
        int y = (int) Math.floor((1 - Math.log(Math.tan(r) + 1 / Math.cos(r)) / Math.PI) / 2 * n);
        return (int) Math.max(0, Math.min(n - 1, y));
    }

    private static List<int[]> tilesInBox(double minLat, double minLon, double maxLat, double maxLon, int z) {
        int x0 = tileX(minLon, z), x1 = tileX(maxLon, z), y0 = tileY(maxLat, z), y1 = tileY(minLat, z);
        long count = (long) (x1 - x0 + 1) * (long) (y1 - y0 + 1);
        if (count > MAX_TILES) return null;
        List<int[]> out = new ArrayList<int[]>((int) count);
        for (int x = x0; x <= x1; x++) for (int y = y0; y <= y1; y++) out.add(new int[]{x, y});
        return out;
    }

    /** כל האריחים שבמרחק k אריחים מהקו (ובקצוות k+1). null אם יש יותר מדי. */
    private static List<int[]> corridorTiles(double[] lat, double[] lon, int z, int k) {
        HashSet<Long> set = new HashSet<Long>();
        int n = lat.length;
        for (int i = 0; i < n; i++) {
            double stepM = 40075016.0 * Math.max(0.2, Math.cos(Math.toRadians(lat[i]))) / (1L << z) * 0.9;
            int ends = (i == 0 || i == n - 1) ? k + 1 : k;
            addAround(set, lat[i], lon[i], z, ends);
            if (i + 1 < n) {
                double d = meters(lat[i], lon[i], lat[i + 1], lon[i + 1]);
                int parts = (int) Math.floor(d / stepM);
                for (int p = 1; p <= parts; p++) {
                    double t = (double) p / (parts + 1);
                    addAround(set, lat[i] + (lat[i + 1] - lat[i]) * t, lon[i] + (lon[i + 1] - lon[i]) * t, z, k);
                }
            }
            if (set.size() > MAX_TILES) return null;
        }
        List<int[]> out = new ArrayList<int[]>(set.size());
        for (Long key : set) out.add(new int[]{(int) (key >> 32), (int) (key & 0xffffffffL)});
        return out;
    }

    private static void addAround(HashSet<Long> set, double lat, double lon, int z, int k) {
        int cx = tileX(lon, z), cy = tileY(lat, z);
        long max = (1L << z) - 1;
        for (int dx = -k; dx <= k; dx++)
            for (int dy = -k; dy <= k; dy++) {
                long x = cx + dx, y = cy + dy;
                if (x < 0 || y < 0 || x > max || y > max) continue;
                set.add((x << 32) | y);
            }
    }

    // ================= גיאומטריה =================
    private static int clamp(int v, int lo, int hi) { return Math.max(lo, Math.min(hi, v)); }

    static double meters(double la1, double lo1, double la2, double lo2) {
        double dy = (la2 - la1) * M_LAT;
        double dx = (lo2 - lo1) * M_LON * Math.cos(Math.toRadians((la1 + la2) / 2));
        return Math.sqrt(dx * dx + dy * dy);
    }

    private static double bearing(double la1, double lo1, double la2, double lo2) {
        double dy = (la2 - la1);
        double dx = (lo2 - lo1) * Math.cos(Math.toRadians((la1 + la2) / 2));
        return Math.toDegrees(Math.atan2(dx, dy));
    }

    private static double normAngle(double a) {
        while (a > 180) a -= 360;
        while (a <= -180) a += 360;
        return a;
    }

    // ================= מפה long->int (פתיחת כתובות) =================
    private static final class LongIntMap {
        private static final long EMPTY = Long.MIN_VALUE;
        long[] keys;
        int[] vals;
        int size, mask;

        LongIntMap(int cap) {
            int c = 16;
            while (c < cap * 2) c <<= 1;
            keys = new long[c];
            Arrays.fill(keys, EMPTY);
            vals = new int[c];
            mask = c - 1;
        }

        private static int hash(long k) {
            k ^= (k >>> 33);
            k *= 0xff51afd7ed558ccdL;
            k ^= (k >>> 33);
            return (int) k;
        }

        int get(long k) {
            int i = hash(k) & mask;
            while (keys[i] != EMPTY) {
                if (keys[i] == k) return vals[i];
                i = (i + 1) & mask;
            }
            return -1;
        }

        void put(long k, int v) {
            if ((size + 1) * 2 > keys.length) rehash();
            int i = hash(k) & mask;
            while (keys[i] != EMPTY) {
                if (keys[i] == k) { vals[i] = v; return; }
                i = (i + 1) & mask;
            }
            keys[i] = k;
            vals[i] = v;
            size++;
        }

        private void rehash() {
            long[] ok = keys;
            int[] ov = vals;
            int c = ok.length * 2;
            keys = new long[c];
            Arrays.fill(keys, EMPTY);
            vals = new int[c];
            mask = c - 1;
            size = 0;
            for (int i = 0; i < ok.length; i++) if (ok[i] != EMPTY) put(ok[i], ov[i]);
        }
    }

    // ================= הגרף =================
    private static final int F_FWD = 1, F_BWD = 2, F_DEAD = 4;       // דגלי קשת
    private static final int W_BRIDGE = 1, W_ROUND = 2;               // דגלי דרך

    private static final class Graph {
        final int mode;
        // צמתים (מיקרו-מעלות)
        int[] nlat = new int[1 << 14], nlon = new int[1 << 14], head = new int[1 << 14];
        int nn;
        final LongIntMap nodeMap = new LongIntMap(1 << 14);
        // קשתות (קטעים בין שני צמתים)
        int[] ea = new int[1 << 14], eb = new int[1 << 14], na = new int[1 << 14], nb = new int[1 << 14], ew = new int[1 << 14];
        float[] elen = new float[1 << 14];
        byte[] ef = new byte[1 << 14];
        int ne;
        final LongIntMap edgeMap = new LongIntMap(1 << 14);
        // דרכים
        float[] wFac = new float[1 << 12];
        byte[] wFlags = new byte[1 << 12];
        int[] wName = new int[1 << 12];
        int nw;
        final ArrayList<String> names = new ArrayList<String>();
        final HashMap<String, Integer> nameIdx = new HashMap<String, Integer>();
        float minFac = Float.MAX_VALUE;
        double lastT;

        Graph(int mode) {
            this.mode = mode;
            names.add("");
            nameIdx.put("", 0);
        }

        double lat(int n) { return nlat[n] * 1e-6; }
        double lon(int n) { return nlon[n] * 1e-6; }

        // ----- הוספת צמתים/קשתות -----
        int nodeFor(int la6, int lo6) {
            long key = (la6 + 90000000L) * 400000000L + (lo6 + 180000000L);
            int i = nodeMap.get(key);
            if (i >= 0) return i;
            i = newNode(la6, lo6);
            nodeMap.put(key, i);
            return i;
        }

        int newNode(int la6, int lo6) {
            if (nn == nlat.length) {
                int c = nn * 2;
                nlat = Arrays.copyOf(nlat, c);
                nlon = Arrays.copyOf(nlon, c);
                head = Arrays.copyOf(head, c);
            }
            nlat[nn] = la6;
            nlon[nn] = lo6;
            head[nn] = -1;
            return nn++;
        }

        double segLen(int u, int v) {
            double dy = (nlat[v] - nlat[u]) * 1e-6 * M_LAT;
            double dx = (nlon[v] - nlon[u]) * 1e-6 * M_LON * Math.cos(Math.toRadians((nlat[u] + nlat[v]) * 0.5e-6));
            return Math.sqrt(dx * dx + dy * dy);
        }

        /** מוסיף קטע u-v. f: מותר u->v, b: מותר v->u. כפילויות (אריחים חופפים) ממוזגות. */
        void addEdge(int u, int v, int way, boolean f, boolean b) {
            if (u == v) return;
            int lo = Math.min(u, v), hi = Math.max(u, v);
            long key = ((long) lo << 32) | hi;
            int e = edgeMap.get(key);
            if (e >= 0) {
                int add = 0;
                if (ea[e] == u) { if (f) add |= F_FWD; if (b) add |= F_BWD; }
                else { if (f) add |= F_BWD; if (b) add |= F_FWD; }
                ef[e] |= add;
                return;
            }
            e = rawEdge(u, v, way, f, b);
            edgeMap.put(key, e);
        }

        int rawEdge(int u, int v, int way, boolean f, boolean b) {
            if (ne >= MAX_EDGES) throw new IllegalStateException("האזור גדול מדי לחישוב מסלול במכשיר");
            if (ne == ea.length) {
                int c = ne * 2;
                ea = Arrays.copyOf(ea, c); eb = Arrays.copyOf(eb, c);
                na = Arrays.copyOf(na, c); nb = Arrays.copyOf(nb, c);
                ew = Arrays.copyOf(ew, c); elen = Arrays.copyOf(elen, c); ef = Arrays.copyOf(ef, c);
            }
            int e = ne++;
            ea[e] = u; eb[e] = v; ew[e] = way;
            elen[e] = (float) segLen(u, v);
            ef[e] = (byte) ((f ? F_FWD : 0) | (b ? F_BWD : 0));
            na[e] = head[u]; head[u] = e;
            nb[e] = head[v]; head[v] = e;
            return e;
        }

        int degree(int n) {
            int d = 0;
            for (int e = head[n]; e >= 0; e = (ea[e] == n ? na[e] : nb[e])) if ((ef[e] & F_DEAD) == 0) d++;
            return d;
        }

        // ----- דרכים -----
        int nameId(String s) {
            Integer i = nameIdx.get(s);
            if (i != null) return i;
            int id = names.size();
            names.add(s);
            nameIdx.put(s, id);
            return id;
        }

        int newWay(float fac, int flags, String name) {
            if (nw == wFac.length) {
                int c = nw * 2;
                wFac = Arrays.copyOf(wFac, c);
                wFlags = Arrays.copyOf(wFlags, c);
                wName = Arrays.copyOf(wName, c);
            }
            wFac[nw] = fac;
            wFlags[nw] = (byte) flags;
            wName[nw] = nameId(name);
            if (fac < minFac) minFac = fac;
            return nw++;
        }

        String edgeName(int e) { return names.get(wName[ew[e]]); }
        boolean isRound(int e) { return (wFlags[ew[e]] & W_ROUND) != 0; }

        void addRaw(RawWay w) {
            if (w.highway == null || w.area || w.lat == null || w.lon == null || w.lat.length < 2) return;
            if (!allowed(mode, w)) return;
            double kmh = speedKmh(mode, w);
            if (kmh <= 0) return;
            double pen = penalty(mode, w.highway);
            int flags = 0;
            if (w.bridge || w.tunnel) flags |= W_BRIDGE;
            boolean round = "roundabout".equals(w.junction) || "circular".equals(w.junction);
            if (round) flags |= W_ROUND;
            int ow = 0; // 0 דו-כיווני, 1 קדימה בלבד, 2 אחורה בלבד
            if (mode != 2) {
                String o = w.oneway;
                if ("yes".equals(o) || "true".equals(o) || "1".equals(o)) ow = 1;
                else if ("-1".equals(o) || "reverse".equals(o)) ow = 2;
                else if (o == null || o.length() == 0) {
                    if (round || "motorway".equals(w.highway) || "motorway_link".equals(w.highway)) ow = 1;
                }
            }
            String nm = w.name != null && w.name.length() > 0 ? w.name : (w.ref != null ? w.ref : "");
            int way = newWay((float) (pen / (kmh / 3.6)), flags, nm);
            int prev = -1;
            int cnt = Math.min(w.lat.length, w.lon.length);
            for (int i = 0; i < cnt; i++) {
                int la6 = (int) Math.round(w.lat[i] * 1e6), lo6 = (int) Math.round(w.lon[i] * 1e6);
                int n = nodeFor(la6, lo6);
                if (prev >= 0 && n != prev) addEdge(prev, n, way, ow != 2, ow != 1);
                prev = n;
            }
        }

        // ----- חיבור קצוות ("פנימיים") שנחתכו בגבול אריח, או כבישים שנפשטו בזום נמוך -----
        LongIntMap cellHead;
        int[] cellEdge, cellNext;
        int nc;
        static final double CELL = 0.002;

        private long cellKey(int cx, int cy) { return ((long) cy << 32) | cx; }

        private void cellAdd(int cx, int cy, int e) {
            long k = cellKey(cx, cy);
            if (nc == cellEdge.length) {
                cellEdge = Arrays.copyOf(cellEdge, nc * 2);
                cellNext = Arrays.copyOf(cellNext, nc * 2);
            }
            cellEdge[nc] = e;
            cellNext[nc] = cellHead.get(k);
            cellHead.put(k, nc);
            nc++;
        }

        private void buildGrid() {
            cellHead = new LongIntMap(Math.max(1024, ne));
            cellEdge = new int[Math.max(1024, ne * 2)];
            cellNext = new int[cellEdge.length];
            nc = 0;
            for (int e = 0; e < ne; e++) {
                if ((ef[e] & F_DEAD) != 0) continue;
                double la1 = lat(ea[e]), lo1 = lon(ea[e]), la2 = lat(eb[e]), lo2 = lon(eb[e]);
                double span = Math.max(Math.abs(la2 - la1), Math.abs(lo2 - lo1));
                int steps = (int) Math.min(5000, Math.max(1, Math.ceil(span / (CELL / 2))));
                long last = Long.MIN_VALUE;
                for (int s = 0; s <= steps; s++) {
                    double t = (double) s / steps;
                    int cx = (int) Math.floor((lo1 + (lo2 - lo1) * t + 180.0) / CELL);
                    int cy = (int) Math.floor((la1 + (la2 - la1) * t + 90.0) / CELL);
                    long k = cellKey(cx, cy);
                    if (k != last) { cellAdd(cx, cy, e); last = k; }
                }
            }
        }

        /** מרחק (מטרים) מנקודה (0,0) לקטע (ax,ay)-(bx,by); lastT = מיקום ההטלה בקטע (0..1). */
        private double segDist(double ax, double ay, double bx, double by) {
            double dx = bx - ax, dy = by - ay;
            double l2 = dx * dx + dy * dy;
            double t = l2 <= 1e-12 ? 0 : -(ax * dx + ay * dy) / l2;
            if (t < 0) t = 0; else if (t > 1) t = 1;
            lastT = t;
            double px = ax + dx * t, py = ay + dy * t;
            return Math.sqrt(px * px + py * py);
        }

        void bridge(double tolM) {
            if (tolM <= 0) return;
            int n0 = nn;
            // קודם אוספים את הצמתים שהם קצה מת, כי החיבורים משנים דרגות
            int[] dead = new int[64];
            int dc = 0;
            for (int n = 0; n < n0; n++) {
                if (degree(n) == 1) {
                    if (dc == dead.length) dead = Arrays.copyOf(dead, dc * 2);
                    dead[dc++] = n;
                }
            }
            if (dc == 0) return;
            buildGrid();
            for (int di = 0; di < dc; di++) {
                int n = dead[di];
                int own = -1;
                for (int e = head[n]; e >= 0; e = (ea[e] == n ? na[e] : nb[e])) if ((ef[e] & F_DEAD) == 0) { own = e; break; }
                if (own < 0) continue;
                int ownWay = ew[own];
                if ((wFlags[ownWay] & W_BRIDGE) != 0) continue;
                double la0 = lat(n), lo0 = lon(n);
                double cosq = Math.cos(Math.toRadians(la0));
                int cx = (int) Math.floor((lo0 + 180.0) / CELL), cy = (int) Math.floor((la0 + 90.0) / CELL);
                double best = tolM;
                int bestE = -1;
                for (int dx = -1; dx <= 1; dx++)
                    for (int dy = -1; dy <= 1; dy++) {
                        int c = cellHead.get(cellKey(cx + dx, cy + dy));
                        for (; c >= 0; c = cellNext[c]) {
                            int e = cellEdge[c];
                            if ((ef[e] & F_DEAD) != 0) continue;
                            int a = ea[e], b = eb[e];
                            if (a == n || b == n) continue;
                            if ((wFlags[ew[e]] & W_BRIDGE) != 0) continue;
                            double ax = (lon(a) - lo0) * M_LON * cosq, ay = (lat(a) - la0) * M_LAT;
                            double bx = (lon(b) - lo0) * M_LON * cosq, by = (lat(b) - la0) * M_LAT;
                            double d = segDist(ax, ay, bx, by);
                            if (d < best) { best = d; bestE = e; }
                        }
                    }
                if (bestE >= 0) {
                    addEdge(n, ea[bestE], ownWay, true, true);
                    addEdge(n, eb[bestE], ownWay, true, true);
                }
            }
            cellHead = null; cellEdge = null; cellNext = null;
        }

        // ----- הצמדת נקודה לכביש הקרוב ביותר (מפצל קטע בצומת חדש) -----
        int snap(double lat0, double lon0, double maxM) {
            double cosq = Math.cos(Math.toRadians(lat0));
            double best = Double.MAX_VALUE, bestT = 0;
            int bestE = -1;
            for (int e = 0; e < ne; e++) {
                if ((ef[e] & F_DEAD) != 0) continue;
                int a = ea[e], b = eb[e];
                double ax = (lon(a) - lon0) * M_LON * cosq, ay = (lat(a) - lat0) * M_LAT;
                double bx = (lon(b) - lon0) * M_LON * cosq, by = (lat(b) - lat0) * M_LAT;
                double d = segDist(ax, ay, bx, by);
                if (d < best) { best = d; bestE = e; bestT = lastT; }
            }
            if (bestE < 0 || best > maxM) return -1;
            int a = ea[bestE], b = eb[bestE];
            if (bestT <= 0.0001) return a;
            if (bestT >= 0.9999) return b;
            int la6 = (int) Math.round(nlat[a] + (nlat[b] - nlat[a]) * bestT);
            int lo6 = (int) Math.round(nlon[a] + (nlon[b] - nlon[a]) * bestT);
            int p = newNode(la6, lo6);
            int way = ew[bestE];
            boolean f = (ef[bestE] & F_FWD) != 0, bk = (ef[bestE] & F_BWD) != 0;
            ef[bestE] |= F_DEAD;
            rawEdge(a, p, way, f, bk);
            rawEdge(p, b, way, f, bk);
            return p;
        }

        // ----- A* -----
        private double[] hk = new double[1024];
        private int[] hv = new int[1024];
        private int hs;

        private void push(double k, int v) {
            if (hs == hk.length) { hk = Arrays.copyOf(hk, hs * 2); hv = Arrays.copyOf(hv, hs * 2); }
            int i = hs++;
            while (i > 0) {
                int p = (i - 1) >> 1;
                if (hk[p] <= k) break;
                hk[i] = hk[p]; hv[i] = hv[p];
                i = p;
            }
            hk[i] = k; hv[i] = v;
        }

        private int pop() {
            int top = hv[0];
            hs--;
            if (hs > 0) {
                double k = hk[hs];
                int v = hv[hs];
                int i = 0;
                while (true) {
                    int c = 2 * i + 1;
                    if (c >= hs) break;
                    if (c + 1 < hs && hk[c + 1] < hk[c]) c++;
                    if (hk[c] >= k) break;
                    hk[i] = hk[c]; hv[i] = hv[c];
                    i = c;
                }
                hk[i] = k; hv[i] = v;
            }
            return top;
        }

        boolean astar(int s, int t, Pass out, Cancel cancel, long deadline) throws Exception {
            double[] gs = new double[nn];
            Arrays.fill(gs, Double.MAX_VALUE);
            int[] pe = new int[nn];
            Arrays.fill(pe, -1);
            boolean[] closed = new boolean[nn];
            double tla = lat(t), tlo = lon(t);
            double cosT = Math.cos(Math.toRadians(tla));
            double hf = minFac == Float.MAX_VALUE ? 0 : minFac;
            hs = 0;
            gs[s] = 0;
            push(0, s);
            int pops = 0;
            boolean found = false;
            while (hs > 0) {
                int u = pop();
                if (closed[u]) continue;
                closed[u] = true;
                if (u == t) { found = true; break; }
                if ((++pops & 4095) == 0) check(cancel, deadline);
                double gu = gs[u];
                for (int e = head[u]; e >= 0; ) {
                    boolean isA = ea[e] == u;
                    int next = isA ? na[e] : nb[e];
                    int fl = ef[e];
                    if ((fl & F_DEAD) == 0 && ((isA && (fl & F_FWD) != 0) || (!isA && (fl & F_BWD) != 0))) {
                        int v = isA ? eb[e] : ea[e];
                        if (!closed[v]) {
                            double ng = gu + elen[e] * wFac[ew[e]];
                            if (ng < gs[v]) {
                                gs[v] = ng;
                                pe[v] = e;
                                double dx = (lon(v) - tlo) * M_LON * cosT, dy = (lat(v) - tla) * M_LAT;
                                push(ng + Math.sqrt(dx * dx + dy * dy) * hf, v);
                            }
                        }
                    }
                    e = next;
                }
            }
            if (!found) return false;
            int cnt = 0;
            for (int v = t; v != s; ) {
                int e = pe[v];
                cnt++;
                v = ea[e] == v ? eb[e] : ea[e];
            }
            int[] edges = new int[cnt], nodes = new int[cnt + 1];
            int v = t;
            nodes[cnt] = t;
            for (int i = cnt - 1; i >= 0; i--) {
                int e = pe[v];
                edges[i] = e;
                v = ea[e] == v ? eb[e] : ea[e];
                nodes[i] = v;
            }
            out.nodes = nodes;
            out.edges = edges;
            out.cost = gs[t];
            return true;
        }
    }

    // ================= כללי כבישים לפי אמצעי הניווט =================
    private static boolean allowed(int mode, RawWay w) {
        String a = w.access;
        if ("no".equals(a) || "private".equals(a) || "agricultural".equals(a) || "forestry".equals(a)) return false;
        if (mode == 0 && ("no".equals(w.motorVehicle) || "private".equals(w.motorVehicle))) return false;
        if (mode == 1 && "no".equals(w.bicycle)) return false;
        if (mode == 2 && "no".equals(w.foot)) return false;
        return true;
    }

    /** מהירות בקמ"ש לסוג הדרך; 0 = אסור לאמצעי הזה. */
    private static double speedKmh(int mode, RawWay w) {
        String h = w.highway;
        if (mode == 0) {
            double s;
            if ("motorway".equals(h)) s = 110;
            else if ("motorway_link".equals(h)) s = 60;
            else if ("trunk".equals(h)) s = 90;
            else if ("trunk_link".equals(h)) s = 50;
            else if ("primary".equals(h)) s = 70;
            else if ("primary_link".equals(h)) s = 45;
            else if ("secondary".equals(h)) s = 60;
            else if ("secondary_link".equals(h)) s = 40;
            else if ("tertiary".equals(h)) s = 50;
            else if ("tertiary_link".equals(h)) s = 35;
            else if ("unclassified".equals(h)) s = 40;
            else if ("residential".equals(h)) s = 30;
            else if ("living_street".equals(h)) s = 10;
            else if ("service".equals(h)) s = 15;
            else if ("road".equals(h)) s = 30;
            else return 0;
            double ms = parseMaxSpeed(w.maxspeed);
            if (ms > 0) s = Math.max(5, ms * 0.85);
            return s;
        }
        if (mode == 1) {
            if ("motorway".equals(h) || "motorway_link".equals(h) || "trunk".equals(h) || "trunk_link".equals(h)) return 0;
            if ("cycleway".equals(h)) return 18;
            if ("path".equals(h)) return 12;
            if ("track".equals(h)) return 10;
            if ("footway".equals(h) || "pedestrian".equals(h) || "steps".equals(h) || "bridleway".equals(h)) return 0;
            if ("primary".equals(h) || "primary_link".equals(h) || "secondary".equals(h) || "secondary_link".equals(h)
                    || "tertiary".equals(h) || "tertiary_link".equals(h) || "unclassified".equals(h) || "residential".equals(h)
                    || "living_street".equals(h) || "service".equals(h) || "road".equals(h)) return 15;
            return 0;
        }
        // הליכה
        if ("motorway".equals(h) || "motorway_link".equals(h) || "trunk".equals(h) || "trunk_link".equals(h)) return 0;
        if ("steps".equals(h)) return 3;
        if ("primary".equals(h) || "primary_link".equals(h) || "secondary".equals(h) || "secondary_link".equals(h)
                || "tertiary".equals(h) || "tertiary_link".equals(h) || "unclassified".equals(h) || "residential".equals(h)
                || "living_street".equals(h) || "service".equals(h) || "road".equals(h) || "footway".equals(h)
                || "pedestrian".equals(h) || "path".equals(h) || "track".equals(h) || "cycleway".equals(h)
                || "bridleway".equals(h) || "corridor".equals(h)) return 5;
        return 0;
    }

    /** מכפיל זמן לדרכים פחות רצויות, כדי שלא ינווטו דרך חניונים ושבילים בלי צורך. */
    private static double penalty(int mode, String h) {
        if (mode == 0) {
            if ("service".equals(h)) return 1.6;
            if ("living_street".equals(h)) return 1.3;
            return 1.0;
        }
        if (mode == 1) {
            if ("primary".equals(h) || "primary_link".equals(h)) return 1.3;
            if ("track".equals(h)) return 1.2;
            return 1.0;
        }
        return 1.0;
    }

    private static double parseMaxSpeed(String s) {
        if (s == null) return 0;
        s = s.trim().toLowerCase();
        int i = 0;
        while (i < s.length() && (Character.isDigit(s.charAt(i)) || s.charAt(i) == '.')) i++;
        if (i == 0) return 0;
        double v;
        try { v = Double.parseDouble(s.substring(0, i)); } catch (NumberFormatException e) { return 0; }
        if (s.indexOf("mph") >= 0) v *= 1.609;
        return v >= 5 && v <= 140 ? v : 0;
    }

    // ================= בניית התוצאה =================
    private static Result finish(Pass p, double oLat, double oLon, double dLat, double dLon, int mode) {
        Graph g = p.g;
        int[] nodes = p.nodes, edges = p.edges;
        int k = edges.length;
        Result r = new Result();
        int cnt = nodes.length + 2;
        r.lat = new double[cnt];
        r.lon = new double[cnt];
        r.lat[0] = oLat; r.lon[0] = oLon;
        for (int i = 0; i < nodes.length; i++) { r.lat[i + 1] = g.lat(nodes[i]); r.lon[i + 1] = g.lon(nodes[i]); }
        r.lat[cnt - 1] = dLat; r.lon[cnt - 1] = dLon;

        double c0 = meters(oLat, oLon, r.lat[1], r.lon[1]);
        double c1 = meters(r.lat[cnt - 2], r.lon[cnt - 2], dLat, dLon);
        double[] cum = new double[nodes.length]; // מרחק מצטבר מראשית המסלול (כולל המחבר הראשון) עד כל צומת
        cum[0] = c0;
        for (int i = 1; i < nodes.length; i++) cum[i] = cum[i - 1] + g.elen[edges[i - 1]];
        double total = cum[nodes.length - 1] + c1;
        r.dist = total;
        r.dur = p.cost + (c0 + c1) / connectorSpeed(mode);

        // ----- הוראות -----
        List<Step> steps = r.steps;
        List<Double> pos = new ArrayList<Double>();
        Step dep = new Step();
        dep.type = "depart"; dep.lat = oLat; dep.lon = oLon;
        dep.name = k > 0 ? g.edgeName(edges[0]) : "";
        steps.add(dep); pos.add(0.0);

        int i = 1;
        while (i < k) {
            int n = nodes[i];
            int ein = edges[i - 1], eout = edges[i];
            if (!g.isRound(ein) && g.isRound(eout)) {
                int m = i;
                while (m < k && g.isRound(edges[m])) m++;
                int exits = 0;
                for (int j = i + 1; j <= m; j++) if (hasNonRound(g, nodes[j])) exits++;
                Step st = new Step();
                st.type = "roundabout";
                st.exit = exits;
                st.lat = g.lat(n); st.lon = g.lon(n);
                st.name = m < k ? g.edgeName(edges[m]) : "";
                steps.add(st); pos.add(cum[i]);
                i = m + 1;
                continue;
            }
            String nin = g.edgeName(ein), nout = g.edgeName(eout);
            boolean nameChanged = nin.length() > 0 && nout.length() > 0 && !nin.equals(nout);
            int deg = g.degree(n);
            if (deg >= 3 || nameChanged) {
                double bIn = bearingBack(g, nodes, cum, i);
                double bOut = bearingAhead(g, nodes, cum, i, k);
                double ang = normAngle(bOut - bIn);
                double a = Math.abs(ang);
                Step st = null;
                if (a > 20) {
                    st = new Step();
                    st.type = "turn";
                    st.mod = modOf(ang);
                } else if (deg >= 3 && nameChanged) {
                    st = new Step();
                    st.type = "new name";
                    st.mod = "straight";
                }
                if (st != null && cum[i] - pos.get(pos.size() - 1) >= 8) {
                    st.lat = g.lat(n); st.lon = g.lon(n);
                    st.name = nout;
                    steps.add(st); pos.add(cum[i]);
                }
            }
            i++;
        }
        Step arr = new Step();
        arr.type = "arrive"; arr.lat = dLat; arr.lon = dLon;
        steps.add(arr); pos.add(total);
        for (int j = 0; j < steps.size() - 1; j++) steps.get(j).dist = Math.max(0, pos.get(j + 1) - pos.get(j));
        return r;
    }

    private static boolean hasNonRound(Graph g, int n) {
        for (int e = g.head[n]; e >= 0; e = (g.ea[e] == n ? g.na[e] : g.nb[e]))
            if ((g.ef[e] & F_DEAD) == 0 && !g.isRound(e)) return true;
        return false;
    }

    private static String modOf(double ang) {
        double a = Math.abs(ang);
        String side = ang > 0 ? "right" : "left";
        if (a > 160) return "uturn";
        if (a > 120) return "sharp " + side;
        if (a > 60) return side;
        return "slight " + side;
    }

    /** כיוון הגעה לצומת i: מהנקודה שנמצאת לפחות 15 מ' לפניו (או תחילת המסלול). */
    private static double bearingBack(Graph g, int[] nodes, double[] cum, int i) {
        int p = i - 1;
        while (p > 0 && cum[i] - cum[p] < 15) p--;
        return bearing(g.lat(nodes[p]), g.lon(nodes[p]), g.lat(nodes[i]), g.lon(nodes[i]));
    }

    /** כיוון יציאה מצומת i: אל הנקודה שנמצאת לפחות 15 מ' אחריו (או סוף המסלול). */
    private static double bearingAhead(Graph g, int[] nodes, double[] cum, int i, int k) {
        int q = i + 1;
        while (q < k && cum[q] - cum[i] < 15) q++;
        return bearing(g.lat(nodes[i]), g.lon(nodes[i]), g.lat(nodes[q]), g.lon(nodes[q]));
    }
}
