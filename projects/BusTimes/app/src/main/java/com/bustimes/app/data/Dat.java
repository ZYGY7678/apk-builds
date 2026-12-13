package com.bustimes.app.data;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;

/** The public transport timetable database (bus.dat). */
public final class Dat {

    public static final class Stop {
        public int id, lat, lon, code;
        public String name, city, street, en;
        /** Patterns that serve this stop and the position inside each pattern. */
        public int[] refP, refPos;
        /** Walking links to other stops (stop id, minutes). */
        public int[] wStop;
        public byte[] wMin;
    }

    public static final class Line {
        public int id, agency, type;
        public String num, from, to;
        public int[] pats;
    }

    public static final class Pat {
        public int id, line;
        public String head;
        public int[] stops;
        /** Per group: minutes from the first stop to every stop. */
        public int[][] cum;
        /** Per group: trip start times (minutes after midnight), ascending. */
        public int[][] start;
        /** Per group: service-set index of every trip. */
        public int[][] ds;
    }

    public final Card f;
    public int firstDate;          // yyyymmdd
    public int days;               // number of calendar days covered
    public int[] dsLo, dsHi;       // service set bitmasks
    public String[] agencies;
    public String built = "";
    public int nStops, perBlock;
    public int[] blockOff;
    public int nLines, lineBase, nPats, patBase;

    // caches
    private final HashMap<Integer, Stop[]> stopBlocks = new HashMap<Integer, Stop[]>();
    private final HashMap<Integer, int[][]> linkBlocks = new HashMap<Integer, int[][]>();
    private final HashMap<Integer, Line> lineCache = new HashMap<Integer, Line>();
    private final HashMap<Integer, Pat> patCache = new HashMap<Integer, Pat>();

    private String[] nKeys;
    private int[] nOffs;
    private int nBlocks;

    private int gLat0, gLon0, gRows, gCols;
    private boolean gridRead;
    private char[] cLat, cLon;

    public Dat(Card c) throws IOException {
        f = c;
        byte[] m = c.read(c.sOff[1], c.sLen[1]);
        int[] p = new int[1];
        firstDate = Card.s32(m, 0);
        days = Card.u16(m, 4);
        p[0] = 6;
        int ns = Card.vint(m, p);
        dsLo = new int[ns];
        dsHi = new int[ns];
        for (int i = 0; i < ns; i++) {
            dsLo[i] = Card.s32(m, p[0]);
            dsHi[i] = Card.s32(m, p[0] + 4);
            p[0] += 8;
        }
        int na = Card.vint(m, p);
        agencies = new String[na];
        for (int i = 0; i < na; i++) agencies[i] = Card.str(m, p);
        built = Card.str(m, p);

        byte[] h = c.read(c.sOff[2], 12);
        p[0] = 0;
        nStops = Card.vint(h, p);
        perBlock = Card.vint(h, p);
        int nb = (nStops + perBlock - 1) / perBlock;
        byte[] t = c.read(c.sOff[2] + p[0], (nb + 1) * 4);
        blockOff = new int[nb + 1];
        for (int i = 0; i <= nb; i++) blockOff[i] = Card.s32(t, i * 4);

        h = c.read(c.sOff[3], 6);
        p[0] = 0;
        nLines = Card.vint(h, p);
        lineBase = p[0];
        h = c.read(c.sOff[4], 6);
        p[0] = 0;
        nPats = Card.vint(h, p);
        patBase = p[0];
    }

    /** Does service set {@code set} run on data-day {@code day}? */
    public boolean on(int set, int day) {
        if (day < 0 || day >= days) return false;
        if (day < 32) return ((dsLo[set] >>> day) & 1) != 0;
        return ((dsHi[set] >>> (day - 32)) & 1) != 0;
    }

    private byte[] blockBytes(int blk) throws IOException {
        return f.read(f.sOff[2] + blockOff[blk], blockOff[blk + 1] - blockOff[blk]);
    }

    public synchronized Stop stop(int id) throws IOException {
        int blk = id / perBlock;
        Stop[] arr = stopBlocks.get(blk);
        if (arr == null) {
            byte[] b = blockBytes(blk);
            int n = Math.min(perBlock, nStops - blk * perBlock);
            arr = new Stop[n];
            int[] p = new int[1];
            for (int i = 0; i < n; i++) {
                Stop s = new Stop();
                s.id = blk * perBlock + i;
                s.lat = Card.s32(b, p[0]);
                s.lon = Card.s32(b, p[0] + 4);
                p[0] += 8;
                s.code = Card.vint(b, p);
                s.name = Card.str(b, p);
                s.city = Card.str(b, p);
                s.street = Card.str(b, p);
                s.en = Card.str(b, p);
                int nr = Card.vint(b, p);
                s.refP = new int[nr];
                s.refPos = new int[nr];
                for (int k = 0; k < nr; k++) {
                    s.refP[k] = Card.vint(b, p);
                    s.refPos[k] = Card.vint(b, p);
                }
                int nw = Card.vint(b, p);
                s.wStop = new int[nw];
                s.wMin = new byte[nw];
                for (int k = 0; k < nw; k++) {
                    s.wStop[k] = Card.vint(b, p);
                    s.wMin[k] = b[p[0]++];
                }
                arr[i] = s;
            }
            if (stopBlocks.size() > 24) stopBlocks.clear();
            stopBlocks.put(blk, arr);
        }
        return arr[id - blk * perBlock];
    }

    /**
     * Compact routing record of a stop:
     * [nRefs, (pat,pos)*nRefs, nWalk, (stop,min)*nWalk].
     */
    public synchronized int[] links(int id) throws IOException {
        int blk = id / perBlock;
        int[][] arr = linkBlocks.get(blk);
        if (arr == null) {
            byte[] b = blockBytes(blk);
            int n = Math.min(perBlock, nStops - blk * perBlock);
            arr = new int[n][];
            int[] p = new int[1];
            for (int i = 0; i < n; i++) {
                p[0] += 8;
                Card.vint(b, p);
                for (int k = 0; k < 4; k++) {
                    int l = Card.vint(b, p);
                    p[0] += l;
                }
                int nr = Card.vint(b, p);
                int save = p[0];
                for (int k = 0; k < nr * 2; k++) Card.vint(b, p);
                int nw = Card.vint(b, p);
                int[] r = new int[2 + nr * 2 + nw * 2];
                p[0] = save;
                r[0] = nr;
                for (int k = 0; k < nr * 2; k++) r[1 + k] = Card.vint(b, p);
                Card.vint(b, p);
                r[1 + nr * 2] = nw;
                for (int k = 0; k < nw; k++) {
                    r[2 + nr * 2 + k * 2] = Card.vint(b, p);
                    r[3 + nr * 2 + k * 2] = b[p[0]++];
                }
                arr[i] = r;
            }
            if (linkBlocks.size() > 40) linkBlocks.clear();
            linkBlocks.put(blk, arr);
        }
        return arr[id - blk * perBlock];
    }

    public synchronized Line line(int id) throws IOException {
        Line l = lineCache.get(id);
        if (l != null) return l;
        byte[] ix = f.read(f.sOff[3] + lineBase + id * 4, 8);
        int a = Card.s32(ix, 0), z = Card.s32(ix, 4);
        byte[] b = f.read(f.sOff[3] + a, z - a);
        int[] p = new int[1];
        l = new Line();
        l.id = id;
        l.num = Card.str(b, p);
        l.agency = Card.vint(b, p);
        l.type = b[p[0]++] & 255;
        l.from = Card.str(b, p);
        l.to = Card.str(b, p);
        int n = Card.vint(b, p);
        l.pats = new int[n];
        for (int i = 0; i < n; i++) l.pats[i] = Card.vint(b, p);
        if (lineCache.size() > 200) lineCache.clear();
        lineCache.put(id, l);
        return l;
    }

    public synchronized Pat pat(int id) throws IOException {
        Pat c = patCache.get(id);
        if (c != null) return c;
        boolean last = id + 1 >= nPats;
        byte[] ix = f.read(f.sOff[4] + patBase + id * 4, last ? 4 : 8);
        int a = Card.s32(ix, 0);
        int z = last ? f.sLen[4] : Card.s32(ix, 4);
        byte[] b = f.read(f.sOff[4] + a, z - a);
        int[] p = new int[1];
        Pat t = new Pat();
        t.id = id;
        t.line = Card.vint(b, p);
        t.head = Card.str(b, p);
        int ns = Card.vint(b, p);
        t.stops = new int[ns];
        for (int i = 0; i < ns; i++) t.stops[i] = Card.vint(b, p);
        int ng = Card.vint(b, p);
        t.cum = new int[ng][];
        t.start = new int[ng][];
        t.ds = new int[ng][];
        for (int g = 0; g < ng; g++) {
            int[] cum = new int[ns];
            for (int i = 1; i < ns; i++) cum[i] = cum[i - 1] + Card.vint(b, p);
            int nt = Card.vint(b, p);
            int[] st = new int[nt];
            int[] ds = new int[nt];
            int acc = 0;
            for (int i = 0; i < nt; i++) {
                acc += Card.vint(b, p);
                st[i] = acc;
                ds[i] = Card.vint(b, p);
            }
            t.cum[g] = cum;
            t.start[g] = st;
            t.ds[g] = ds;
        }
        if (patCache.size() > 400) patCache.clear();
        patCache.put(id, t);
        return t;
    }

    public synchronized void dropCaches() {
        patCache.clear();
        stopBlocks.clear();
        linkBlocks.clear();
        lineCache.clear();
    }

    // ---------------- line number search ----------------

    public static int numPart(String s) {
        int n = 0, i = 0;
        while (i < s.length() && s.charAt(i) >= '0' && s.charAt(i) <= '9') {
            n = n * 10 + s.charAt(i) - '0';
            i++;
        }
        return n;
    }

    public static String rest(String s) {
        int i = 0;
        while (i < s.length() && s.charAt(i) >= '0' && s.charAt(i) <= '9') i++;
        return s.substring(i);
    }

    public static int cmpNum(String a, String b) {
        int x = numPart(a), y = numPart(b);
        if (x != y) return x < y ? -1 : 1;
        return rest(a).compareTo(rest(b));
    }

    /** Lines whose number equals {@code num}; with {@code prefix} also 5א, 5ב ... for "5". */
    public List<Line> findLines(String num, boolean prefix) throws IOException {
        List<Line> out = new ArrayList<Line>();
        int lo = 0, hi = nLines - 1, first = nLines;
        while (lo <= hi) {
            int mid = (lo + hi) >> 1;
            if (cmpNum(line(mid).num, num) >= 0) {
                first = mid;
                hi = mid - 1;
            } else {
                lo = mid + 1;
            }
        }
        for (int i = first; i < nLines && out.size() < 120; i++) {
            Line l = line(i);
            if (!l.num.equals(num)) {
                if (!prefix) break;
                if (!l.num.startsWith(num)) break;
                if (numPart(l.num) != numPart(num)) break;
            }
            out.add(l);
        }
        return out;
    }

    // ---------------- stop search ----------------

    private void nameIndex() throws IOException {
        if (nKeys != null) return;
        int base = f.sOff[5];
        int l = Card.s32(f.read(base, 4), 0);
        byte[] b = f.read(base + 4, l);
        int[] p = new int[1];
        int n = Card.vint(b, p);
        String[] k = new String[n];
        int[] o = new int[n];
        for (int i = 0; i < n; i++) {
            k[i] = Card.str(b, p);
            o[i] = Card.s32(b, p[0]);
            p[0] += 4;
        }
        nBlocks = base + 4 + l;
        nOffs = o;
        nKeys = k;
    }

    /** Stop ids whose normalized name starts with {@code prefix} (already normalized). */
    public synchronized List<Integer> findStops(String prefix, int max) throws IOException {
        nameIndex();
        List<Integer> out = new ArrayList<Integer>();
        int lo = 0, hi = nKeys.length - 1, startBlk = 0;
        while (lo <= hi) {
            int mid = (lo + hi) >> 1;
            if (nKeys[mid].compareTo(prefix) >= 0) {
                hi = mid - 1;
            } else {
                startBlk = mid;
                lo = mid + 1;
            }
        }
        int total = f.sLen[5] - (nBlocks - f.sOff[5]);
        boolean done = false;
        for (int bi = startBlk; bi < nKeys.length && !done; bi++) {
            int end = bi + 1 >= nOffs.length ? total : nOffs[bi + 1];
            byte[] b = f.read(nBlocks + nOffs[bi], end - nOffs[bi]);
            int[] p = new int[1];
            int cnt = Card.vint(b, p);
            for (int i = 0; i < cnt; i++) {
                String name = Card.str(b, p);
                int id = Card.vint(b, p);
                if (name.compareTo(prefix) < 0) continue;
                if (!name.startsWith(prefix)) {
                    done = true;
                    break;
                }
                Integer v = Integer.valueOf(id);
                if (!out.contains(v)) out.add(v);
                if (out.size() >= max) {
                    done = true;
                    break;
                }
            }
        }
        return out;
    }

    /** Stop id for the 5-digit number on the sign, or -1. */
    public int byCode(int code) throws IOException {
        int base = f.sOff[7];
        int n = Card.s32(f.read(base, 4), 0);
        int lo = 0, hi = n - 1;
        while (lo <= hi) {
            int mid = (lo + hi) >> 1;
            byte[] r = f.read(base + 4 + mid * 6, 6);
            int c = Card.s32(r, 0);
            if (c < code) lo = mid + 1;
            else if (c > code) hi = mid - 1;
            else return Card.u16(r, 4);
        }
        return -1;
    }

    // ---------------- geography ----------------

    public synchronized void coords() throws IOException {
        if (cLat != null) return;
        byte[] b = f.read(f.sOff[8], nStops * 4);
        char[] la = new char[nStops];
        char[] lo = new char[nStops];
        for (int i = 0; i < nStops; i++) {
            la[i] = (char) Card.u16(b, i * 4);
            lo[i] = (char) Card.u16(b, i * 4 + 2);
        }
        cLat = la;
        cLon = lo;
    }

    public int lat(int id) {
        return 29000000 + cLat[id] * 100;
    }

    public int lon(int id) {
        return 34000000 + cLon[id] * 100;
    }

    /** Approximate distance in metres between two points given in 1e-6 degrees. */
    public static int dist(int lat1, int lon1, int lat2, int lon2) {
        float dy = (lat2 - lat1) * 0.11132f;
        float dx = (lon2 - lon1) * 0.09491f;
        return (int) Math.sqrt(dx * dx + dy * dy);
    }

    /** Stop ids within {@code radius} metres of the point, nearest first, at most {@code max}. */
    public synchronized List<Integer> near(int lat, int lon, int radius, int max) throws IOException {
        int base = f.sOff[6];
        if (!gridRead) {
            byte[] h = f.read(base, 12);
            gLat0 = Card.s32(h, 0);
            gLon0 = Card.s32(h, 4);
            gRows = Card.u16(h, 8);
            gCols = Card.u16(h, 10);
            gridRead = true;
        }
        coords();
        int rr = radius / 1100 + 1;
        int rc = radius / 940 + 1;
        int row0 = (lat - gLat0) / 10000;
        int col0 = (lon - gLon0) / 10000;
        List<Integer> out = new ArrayList<Integer>();
        int[] ds = new int[256];
        int cnt = 0;
        for (int row = row0 - rr; row <= row0 + rr; row++) {
            if (row < 0 || row >= gRows) continue;
            int c1 = Math.max(0, col0 - rc);
            int c2 = Math.min(gCols - 1, col0 + rc);
            if (c2 < c1) continue;
            byte[] t = f.read(base + 12 + (row * gCols + c1) * 4, (c2 - c1 + 2) * 4);
            int a = Card.s32(t, 0);
            int z = Card.s32(t, (c2 - c1 + 1) * 4);
            if (z <= a) continue;
            byte[] data = f.read(base + a, z - a);
            int[] p = new int[1];
            while (p[0] < data.length) {
                int id = Card.vint(data, p);
                int d = dist(lat, lon, lat(id), lon(id));
                if (d > radius) continue;
                int pos = cnt;
                while (pos > 0 && ds[pos - 1] > d) pos--;
                if (pos >= max) continue;
                if (cnt == ds.length) continue;
                for (int k = Math.min(cnt, max - 1); k > pos; k--) ds[k] = ds[k - 1];
                ds[pos] = d;
                out.add(pos, Integer.valueOf(id));
                if (cnt < max) cnt++;
                if (out.size() > max) out.remove(out.size() - 1);
            }
        }
        return out;
    }
}