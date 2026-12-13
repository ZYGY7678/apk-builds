package com.bustimes.app.data;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/** Optional address / place search backed by the map file (israel.map, "ILMP"). */
public final class Places {

    public static final class Hit {
        public int kind, cat, lat, lon, dist, score;
        public String name, city, house;
    }

    private final Card f;
    private String[] keys;
    private int[] offs;
    private int blocks;
    public volatile boolean cancel;

    public Places(Card c) {
        f = c;
    }

    private void index() throws IOException {
        if (keys != null) return;
        int base = f.sOff[5];
        int l = Card.s32(f.read(base, 4), 0);
        byte[] b = f.read(base + 4, l);
        int[] p = new int[1];
        int n = Card.vint(b, p);
        String[] k = new String[n];
        int[] o = new int[n];
        for (int i = 0; i < n; i++) {
            int len = Card.vint(b, p);
            k[i] = Card.utf8(b, p[0], len);
            p[0] += len;
            o[i] = Card.s32(b, p[0]);
            p[0] += 4;
        }
        blocks = base + 4 + l;
        offs = o;
        keys = k;
    }

    public void release() {
        keys = null;
        offs = null;
    }

    /** Normalised form used for searching: no vowel points, final letters folded, lower case, single spaces. */
    public static String norm(String s) {
        StringBuilder sb = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c >= 1425 && c <= 1479) continue;
            if (c == 1498) c = 1499;
            else if (c == 1501) c = 1502;
            else if (c == 1503) c = 1504;
            else if (c == 1507) c = 1508;
            else if (c == 1509) c = 1510;
            if (c >= 'A' && c <= 'Z') c = (char) (c + 32);
            if ((c >= 1488 && c <= 1514) || (c >= '0' && c <= '9') || (c >= 'a' && c <= 'z')) {
                sb.append(c);
            } else if (sb.length() > 0 && sb.charAt(sb.length() - 1) != ' ') {
                sb.append(' ');
            }
        }
        int n = sb.length();
        while (n > 0 && sb.charAt(n - 1) == ' ') n--;
        sb.setLength(n);
        StringBuilder o = new StringBuilder(n);
        for (int i = 0; i < n; i++) {
            char c = sb.charAt(i);
            if ((c == 1493 || c == 1497) && o.length() > 0 && o.charAt(o.length() - 1) == c) continue;
            o.append(c);
        }
        return o.toString();
    }

    private static boolean isNumber(String s) {
        return s.length() > 0 && s.charAt(0) >= '0' && s.charAt(0) <= '9';
    }

    private static String join(List<String> v, int a, int b) {
        StringBuilder sb = new StringBuilder();
        for (int i = a; i < b; i++) {
            if (sb.length() > 0) sb.append(' ');
            sb.append(v.get(i));
        }
        return sb.toString();
    }

    public List<Hit> search(String query, int lat, int lon) throws IOException {
        index();
        cancel = false;
        String q = norm(query);
        List<String> toks = new ArrayList<String>();
        String house = "";
        int i = 0;
        while (i < q.length()) {
            int e = q.indexOf(' ', i);
            if (e < 0) e = q.length();
            String t = q.substring(i, e);
            if (isNumber(t) && house.length() == 0 && toks.size() > 0) house = t;
            else toks.add(t);
            i = e + 1;
        }
        if (toks.size() > 1 && (toks.get(0).equals("רחוב") || toks.get(0).equals("רח"))) toks.remove(0);
        List<Hit> out = new ArrayList<Hit>();
        for (int split = toks.size(); split >= 1 && out.size() == 0; split--) {
            String name = join(toks, 0, split);
            String city = join(toks, split, toks.size());
            scan(name, city, house, lat, lon, out);
            if (out.size() == 0 && house.length() > 0) scan(name, city, "", lat, lon, out);
        }
        return out;
    }

    private void scan(String prefix, String cityPrefix, String house, int lat, int lon, List<Hit> res) throws IOException {
        if (prefix.length() == 0) return;
        int lo = 0, hi = keys.length - 1, startBlk = 0;
        while (lo <= hi) {
            int mid = (lo + hi) >> 1;
            if (keys[mid].compareTo(prefix) >= 0) {
                hi = mid - 1;
            } else {
                startBlk = mid;
                lo = mid + 1;
            }
        }
        int seen = 0;
        Hit[] top = new Hit[60];
        int nTop = 0;
        boolean done = false;
        int total = f.sLen[5] - (blocks - f.sOff[5]);
        for (int bi = startBlk; bi < keys.length && !done && !cancel; bi++) {
            int end = bi + 1 >= offs.length ? total : offs[bi + 1];
            byte[] b = f.read(blocks + offs[bi], end - offs[bi]);
            int[] p = new int[1];
            int cnt = Card.vint(b, p);
            for (int e = 0; e < cnt; e++) {
                int kind = b[p[0]] & 255;
                int cat = b[p[0] + 1] & 255;
                p[0] += 2;
                int l = Card.vint(b, p);
                String name = Card.utf8(b, p[0], l);
                p[0] += l;
                l = Card.vint(b, p);
                String city = Card.utf8(b, p[0], l);
                p[0] += l;
                l = Card.vint(b, p);
                String hs = Card.utf8(b, p[0], l);
                p[0] += l;
                int hl = Card.s32(b, p[0]);
                int ho = Card.s32(b, p[0] + 4);
                p[0] += 8;
                String nn = norm(name);
                if (nn.compareTo(prefix) < 0) continue;
                if (!nn.startsWith(prefix)) {
                    done = true;
                    break;
                }
                if (++seen > 20000) {
                    done = true;
                    break;
                }
                if (house.length() > 0) {
                    if (kind != 3) continue;
                    if (!norm(hs).equals(house)) continue;
                } else if (kind == 3) {
                    continue;
                }
                if (cityPrefix.length() > 0) {
                    String nc = norm(city);
                    if (!nc.startsWith(cityPrefix) && nc.indexOf(" " + cityPrefix) < 0) continue;
                }
                Hit h = new Hit();
                h.kind = kind;
                h.cat = cat;
                h.name = name;
                h.city = city;
                h.house = hs;
                h.lat = hl;
                h.lon = ho;
                h.dist = Dat.dist(lat, lon, hl, ho);
                boolean exact = nn.length() == prefix.length();
                boolean word = !exact && nn.charAt(prefix.length()) == ' ';
                int score;
                if (kind == 1 && (exact || word)) score = 0;
                else if (exact) score = 1000;
                else if (word) score = 50000;
                else score = 1000000;
                score += h.dist / 1000;
                if (kind == 1) score -= cat <= 1 ? 600 : (cat == 2 ? 300 : 100);
                else if (kind == 4) score += 20;
                h.score = score;
                if (nTop < top.length) {
                    top[nTop++] = h;
                } else if (score < top[nTop - 1].score) {
                    top[nTop - 1] = h;
                } else {
                    continue;
                }
                for (int k = nTop - 1; k > 0 && top[k].score < top[k - 1].score; k--) {
                    Hit t = top[k];
                    top[k] = top[k - 1];
                    top[k - 1] = t;
                }
            }
        }
        for (int k = 0; k < nTop; k++) res.add(top[k]);
    }
}